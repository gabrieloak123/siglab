package br.ufrn.dimap.siglab.service;

import br.ufrn.dimap.siglab.framework.recommendation.FeedPage;
import br.ufrn.dimap.siglab.framework.recommendation.RecommendationEngine;
import br.ufrn.dimap.siglab.framework.recommendation.RecommendationEngine.Ranked;
import br.ufrn.dimap.siglab.framework.recommendation.RecommendationPolicy;
import br.ufrn.dimap.siglab.framework.recommendation.SocialRecommendation;
import br.ufrn.dimap.siglab.recommendation.EligibleCandidates;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.nio.charset.StandardCharsets;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.OptionalLong;
import java.util.function.Consumer;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class GraphRecommendation implements SocialRecommendation {
    private static final int FETCH_SIZE = 256;
    private static final int PEOPLE_LIMIT = 3;
    private static final int GROUP_LIMIT = 3;
    private static final Comparator<FeedCandidate> FEED_TIE_BREAK = Comparator
            .comparing(FeedCandidate::createdAt, Comparator.nullsLast(Comparator.reverseOrder()))
            .thenComparingLong(FeedCandidate::id);
    private static final RecommendationPolicy<FeedCandidate> FEED_POLICY = new RecommendationPolicy<>(
            GraphRecommendation::pathScore, FEED_TIE_BREAK, FEED_TIE_BREAK);
    private static final RecommendationPolicy<Suggestion<Long>> PEOPLE_POLICY = suggestionPolicy();
    private static final RecommendationPolicy<Suggestion<String>> GROUP_POLICY = suggestionPolicy();
    private final NamedParameterJdbcTemplate jdbc;

    public GraphRecommendation(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public List<Long> people(Long userId) {
        return suggest("""
            WITH eligible AS (%s),
            connections AS (
                SELECT next_follow.followed_id AS id, count(*) AS score
                FROM researcher_follows direct_follow
                JOIN researcher_follows next_follow ON next_follow.follower_id = direct_follow.followed_id
                JOIN eligible e ON e.id = next_follow.followed_id
                WHERE direct_follow.follower_id = :userId
                GROUP BY next_follow.followed_id
            ),
            shared_groups AS (
                SELECT member.user_id AS id, count(*) AS score
                FROM user_research_group mine
                JOIN user_research_group member ON member.group_id = mine.group_id
                JOIN eligible e ON e.id = member.user_id
                WHERE mine.user_id = :userId
                GROUP BY member.user_id
            ),
            followed_group_members AS (
                SELECT member.user_id AS id, count(*) AS score
                FROM group_follows followed
                JOIN user_research_group member ON member.group_id = followed.group_id
                JOIN eligible e ON e.id = member.user_id
                WHERE followed.follower_id = :userId
                GROUP BY member.user_id
            ),
            recent_followers AS (
                SELECT followed_id AS id, count(*) AS total
                FROM researcher_follows
                WHERE created_at >= now() - interval '30 days'
                GROUP BY followed_id
            )
            SELECT candidate.id, connections.score AS common_connections,
                shared_groups.score AS shared_groups, followed_group_members.score AS followed_group_memberships,
                row_number() OVER (
                    ORDER BY COALESCE(recent_followers.total, 0) DESC, candidate.id ASC
                ) AS tie_break_rank
            FROM eligible candidate
            LEFT JOIN connections ON connections.id = candidate.id
            LEFT JOIN shared_groups ON shared_groups.id = candidate.id
            LEFT JOIN followed_group_members ON followed_group_members.id = candidate.id
            LEFT JOIN recent_followers ON recent_followers.id = candidate.id
            """.formatted(EligibleCandidates.PEOPLE), Map.of("userId", userId), Long.class,
            PEOPLE_LIMIT, PEOPLE_POLICY, "commonConnections", "common_connections",
            "sharedGroups", "shared_groups", "followedGroupMemberships", "followed_group_memberships");
    }

    @Override
    public List<String> groups(Long userId) {
        return suggest("""
            WITH eligible AS (%s),
            followed_members AS (
                SELECT member.group_id, count(*) AS score
                FROM researcher_follows f
                JOIN user_research_group member ON member.user_id = f.followed_id
                JOIN eligible e ON e.group_id = member.group_id
                WHERE f.follower_id = :userId
                GROUP BY member.group_id
            ),
            recent_followers AS (
                SELECT group_id, count(*) AS total
                FROM group_follows
                WHERE created_at >= now() - interval '30 days'
                GROUP BY group_id
            )
            SELECT candidate.group_id AS id, followed_members.score AS followed_members,
                row_number() OVER (
                    ORDER BY COALESCE(recent_followers.total, 0) DESC, candidate.group_id ASC
                ) AS tie_break_rank
            FROM eligible candidate
            LEFT JOIN followed_members ON followed_members.group_id = candidate.group_id
            LEFT JOIN recent_followers ON recent_followers.group_id = candidate.group_id
            """.formatted(EligibleCandidates.GROUPS), Map.of("userId", userId), String.class,
            GROUP_LIMIT, GROUP_POLICY, "followedMembers", "followed_members");
    }

    @Override
    public FeedPage<Long> posts(Long userId, boolean followedOnly, String cursor, int pageSize) {
        if (pageSize <= 0) throw new IllegalArgumentException("pageSize must be positive");
        var after = decodeCursor(cursor, userId, followedOnly);
        var engine = new RecommendationEngine<>(pageSize + 1, FEED_POLICY);
        scan("""
            WITH eligible AS (%s),
            followed_likes AS (
                SELECT p.id, count(*) AS score
                FROM eligible p
                JOIN post_likes l ON l.post_id = p.id
                JOIN researcher_follows f ON f.followed_id = l.user_id
                WHERE f.follower_id = :userId
                GROUP BY p.id
            ),
            followed_authors AS (
                SELECT p.id, count(*) AS score
                FROM eligible p
                JOIN researcher_follows f ON f.followed_id = p.publisher_user_id
                WHERE f.follower_id = :userId
                GROUP BY p.id
            ),
            followed_groups AS (
                SELECT p.id, count(*) AS score
                FROM eligible p
                JOIN group_follows f ON f.group_id = p.group_id
                WHERE f.follower_id = :userId
                GROUP BY p.id
            )
            SELECT p.id, p.created_at::timestamp AS created_at, followed_likes.score AS followed_likes,
                followed_authors.score AS followed_authors, followed_groups.score AS followed_groups
            FROM eligible p
            LEFT JOIN followed_likes ON followed_likes.id = p.id
            LEFT JOIN followed_authors ON followed_authors.id = p.id
            LEFT JOIN followed_groups ON followed_groups.id = p.id
            """.formatted(EligibleCandidates.POSTS),
            Map.of("userId", userId, "followedOnly", followedOnly), (row, index) -> new FeedRow(
                    new FeedCandidate(row.getLong("id"), row.getObject("created_at", LocalDateTime.class)),
                    Map.of("followedLikes", row.getLong("followed_likes"),
                           "followedAuthors", row.getLong("followed_authors"),
                           "followedGroups", row.getLong("followed_groups"))),
            row -> engine.accept(row.candidate(), row.criteria(), after));

        var ranked = engine.results();
        String nextCursor = ranked.size() > pageSize
                ? encodeCursor(ranked.get(pageSize - 1), userId, followedOnly) : null;
        return new FeedPage<>(ranked.stream().limit(pageSize)
                .map(entry -> entry.candidate().id()).toList(), nextCursor);
    }

    private static <I> RecommendationPolicy<Suggestion<I>> suggestionPolicy() {
        Comparator<Suggestion<I>> tieBreak = Comparator.comparingLong(Suggestion::tieBreakRank);
        return new RecommendationPolicy<>(GraphRecommendation::pathScore, tieBreak, tieBreak);
    }

    private static OptionalLong pathScore(Map<String, Long> criteria) {
        long score = criteria.values().stream().mapToLong(Long::longValue).sum();
        return score > 0 ? OptionalLong.of(score) : OptionalLong.empty();
    }

    private <I> List<I> suggest(String sql, Map<String, ?> parameters, Class<I> idType, int limit,
                               RecommendationPolicy<Suggestion<I>> policy, String... criteriaColumns) {
        var engine = new RecommendationEngine<>(limit, policy);
        scan(sql, parameters, (row, index) -> new SuggestionRow<>(
                new Suggestion<>(row.getObject("id", idType), row.getLong("tie_break_rank")),
                readCriteria(row, criteriaColumns)), row -> engine.accept(row.candidate(), row.criteria(), null));
        return engine.results().stream().map(entry -> entry.candidate().id()).toList();
    }

    private static Map<String, Long> readCriteria(ResultSet row, String[] criteriaColumns) throws SQLException {
        var criteria = new java.util.HashMap<String, Long>();
        for (int i = 0; i < criteriaColumns.length; i += 2) {
            criteria.put(criteriaColumns[i], row.getLong(criteriaColumns[i + 1]));
        }
        return Map.copyOf(criteria);
    }

    private <T> void scan(String sql, Map<String, ?> parameters, RowMapper<T> mapper, Consumer<T> accept) {
        jdbc.execute(sql, parameters, statement -> {
            statement.setFetchSize(FETCH_SIZE);
            try (var rows = statement.executeQuery()) {
                int index = 0;
                while (rows.next()) accept.accept(mapper.mapRow(rows, index++));
            }
            return null;
        });
    }

    private static String encodeCursor(Ranked<FeedCandidate> rank, Long userId, boolean followedOnly) {
        var post = rank.candidate();
        String score = rank.score().isPresent() ? Long.toString(rank.score().getAsLong()) : "";
        String date = post.createdAt() == null ? "" : post.createdAt().toString();
        String text = String.join("|", userId.toString(), Boolean.toString(followedOnly),
                score, date, Long.toString(post.id()));
        return Base64.getUrlEncoder().withoutPadding().encodeToString(text.getBytes(StandardCharsets.UTF_8));
    }

    private static Ranked<FeedCandidate> decodeCursor(String cursor, Long userId, boolean followedOnly) {
        if (cursor == null) return null;
        try {
            if (cursor.length() > 256) throw new IllegalArgumentException();
            String text = new String(Base64.getUrlDecoder().decode(cursor), StandardCharsets.UTF_8);
            String[] fields = text.split("\\|", -1);
            if (fields.length != 5 || !fields[0].equals(userId.toString())
                    || !fields[1].equals(Boolean.toString(followedOnly))) {
                throw new IllegalArgumentException();
            }
            var post = new FeedCandidate(Long.parseLong(fields[4]),
                    fields[3].isEmpty() ? null : LocalDateTime.parse(fields[3]));
            var score = fields[2].isEmpty() ? OptionalLong.empty() : OptionalLong.of(Long.parseLong(fields[2]));
            return new Ranked<>(post, score);
        } catch (IllegalArgumentException | java.time.DateTimeException ex) {
            throw new IllegalArgumentException("Cursor inválido para este feed.");
        }
    }

    private record Suggestion<I>(I id, long tieBreakRank) {}
    private record SuggestionRow<I>(Suggestion<I> candidate, Map<String, Long> criteria) {}
    private record FeedCandidate(long id, LocalDateTime createdAt) {}
    private record FeedRow(FeedCandidate candidate, Map<String, Long> criteria) {}
}
