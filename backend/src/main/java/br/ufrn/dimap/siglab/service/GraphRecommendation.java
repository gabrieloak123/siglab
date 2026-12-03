package br.ufrn.dimap.siglab.service;

import br.ufrn.dimap.siglab.recommendation.EligibleCandidates;
import br.ufrn.dimap.siglab.recommendation.SocialRecommendation;
import java.util.List;
import java.util.Map;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;

@Service
public class GraphRecommendation implements SocialRecommendation {
    private final NamedParameterJdbcTemplate jdbc;

    public GraphRecommendation(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public List<Long> people(Long userId) {
        return jdbc.queryForList("""
            WITH eligible AS (%s),
            paths AS (
                SELECT next_follow.followed_id AS candidate_id
                FROM researcher_follows direct_follow
                JOIN researcher_follows next_follow ON next_follow.follower_id = direct_follow.followed_id
                WHERE direct_follow.follower_id = :userId
                UNION ALL
                SELECT peer.id
                FROM users viewer
                JOIN user_research_group mine ON mine.user_email = viewer.email
                JOIN user_research_group member ON member.group_id = mine.group_id
                JOIN users peer ON peer.email = member.user_email
                WHERE viewer.id = :userId
            ),
            scores AS (
                SELECT candidate_id, count(*) AS score FROM paths GROUP BY candidate_id
            )
            SELECT candidate.id FROM eligible candidate
            LEFT JOIN scores ON scores.candidate_id = candidate.id
            ORDER BY COALESCE(scores.score, 0) DESC,
                (SELECT count(*) FROM researcher_follows f
                 WHERE f.followed_id = candidate.id
                   AND f.created_at >= now() - interval '30 days') DESC,
                candidate.id ASC
            LIMIT 3
            """.formatted(EligibleCandidates.PEOPLE), Map.of("userId", userId), Long.class);
    }

    @Override
    public List<String> groups(Long userId) {
        return jdbc.queryForList("""
            WITH eligible AS (%s),
            scores AS (
                SELECT member.group_id, count(*) AS score
                FROM researcher_follows f
                JOIN users followed ON followed.id = f.followed_id
                JOIN user_research_group member ON member.user_email = followed.email
                WHERE f.follower_id = :userId
                GROUP BY member.group_id
            )
            SELECT candidate.group_id FROM eligible candidate
            LEFT JOIN scores ON scores.group_id = candidate.group_id
            ORDER BY COALESCE(scores.score, 0) DESC,
                (SELECT count(*) FROM group_follows f
                 WHERE f.group_id = candidate.group_id
                   AND f.created_at >= now() - interval '30 days') DESC,
                candidate.group_id ASC
            LIMIT 3
            """.formatted(EligibleCandidates.GROUPS), Map.of("userId", userId), String.class);
    }

    @Override
    public List<Long> posts(Long userId, boolean followedOnly) {
        return jdbc.queryForList("""
            WITH eligible AS (%s),
            paths AS (
                SELECT p.id AS post_id
                FROM eligible p
                JOIN post_likes l ON l.post_id = p.id
                JOIN researcher_follows f ON f.followed_id = l.user_id
                WHERE f.follower_id = :userId
                UNION ALL
                SELECT p.id
                FROM eligible p
                JOIN researcher_follows f ON f.followed_id = p.publisher_user_id
                WHERE f.follower_id = :userId
                UNION ALL
                SELECT p.id
                FROM eligible p
                JOIN group_follows f ON f.group_id = p.group_id
                WHERE f.follower_id = :userId
            ),
            scores AS (
                SELECT post_id, count(*) AS score FROM paths GROUP BY post_id
            )
            SELECT p.id FROM eligible p
            LEFT JOIN scores ON scores.post_id = p.id
            ORDER BY COALESCE(scores.score, 0) DESC,
                p.created_at DESC NULLS LAST, p.id ASC
            """.formatted(EligibleCandidates.POSTS),
            Map.of("userId", userId, "followedOnly", followedOnly), Long.class);
    }
}
