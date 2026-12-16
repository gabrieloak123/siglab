package br.ufrn.dimap.siglab.repository;

import br.ufrn.dimap.siglab.recommendation.EligibleCandidates;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

@Repository
public class VectorRepository {
    private static final String PROFILE = """
        (SELECT base.user_id,
          CASE WHEN base.embedding IS NOT NULL AND liked.embedding IS NOT NULL THEN
            l2_normalize(base.embedding) + l2_normalize(base.embedding) +
            l2_normalize(base.embedding) + l2_normalize(base.embedding) + l2_normalize(liked.embedding)
          ELSE COALESCE(base.embedding, liked.embedding) END AS embedding
         FROM (SELECT u.id AS user_id,
           CASE WHEN declared.embedding IS NOT NULL AND discovered.embedding IS NOT NULL
                THEN l2_normalize(declared.embedding) + l2_normalize(discovered.embedding)
                ELSE COALESCE(declared.embedding, discovered.embedding) END AS embedding
           FROM users u LEFT JOIN user_vectors declared ON declared.user_id=u.id
           LEFT JOIN user_discovery_vectors discovered ON discovered.user_id=u.id
           WHERE u.id = :userId) base
         LEFT JOIN LATERAL (
           SELECT l2_normalize(avg(v.embedding)) AS embedding
           FROM post_likes l
           JOIN post_vectors v ON v.post_id = l.post_id
           WHERE l.user_id = base.user_id
         ) liked ON true) mine
        """;
    private final JdbcTemplate jdbc;
    private final NamedParameterJdbcTemplate candidates;

    public VectorRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
        this.candidates = new NamedParameterJdbcTemplate(jdbc);
    }

    public static String literal(float[] vector) {
        if (vector == null || vector.length != 1024) throw new IllegalArgumentException("Vetor deve ter 1024 dimensões.");
        StringBuilder out = new StringBuilder("[");
        for (int i = 0; i < vector.length; i++) {
            if (!Float.isFinite(vector[i])) throw new IllegalArgumentException("Vetor contém valor não finito.");
            if (i > 0) out.append(',');
            out.append(vector[i]);
        }
        return out.append(']').toString();
    }

    public void user(Long id, float[] vector) {
        jdbc.update("INSERT INTO user_vectors(user_id, embedding) VALUES (?, ?::vector) ON CONFLICT(user_id) DO UPDATE SET embedding=EXCLUDED.embedding", id, literal(vector));
    }
    public void group(String id, float[] vector) {
        jdbc.update("INSERT INTO group_vectors(group_id, embedding) VALUES (?, ?::vector) ON CONFLICT(group_id) DO UPDATE SET embedding=EXCLUDED.embedding", id, literal(vector));
    }
    public void post(Long id, float[] vector) {
        jdbc.update("INSERT INTO post_vectors(post_id, embedding) VALUES (?, ?::vector) ON CONFLICT(post_id) DO UPDATE SET embedding=EXCLUDED.embedding", id, literal(vector));
    }
    public List<Long> missingUsers() {
        return jdbc.queryForList("SELECT u.id FROM users u LEFT JOIN user_vectors v ON v.user_id=u.id WHERE v.user_id IS NULL", Long.class);
    }
    public List<String> missingGroups() {
        return jdbc.queryForList("SELECT g.group_id FROM fan_group g LEFT JOIN group_vectors v ON v.group_id=g.group_id WHERE v.group_id IS NULL", String.class);
    }
    public List<Long> missingPosts() {
        return jdbc.queryForList("SELECT p.id FROM posts p LEFT JOIN post_vectors v ON v.post_id=p.id WHERE v.post_id IS NULL", Long.class);
    }

    public record Candidate<I>(I id, Double cosine, long recentActivity, LocalDateTime createdAt) {}

    public void scorePeople(Long userId, Consumer<Candidate<Long>> accept) {
        scan("""
            WITH eligible AS (%s), activity AS (
                SELECT f.followed_id AS id, count(*) AS recent_activity
                FROM user_follows f
                JOIN eligible e ON e.id = f.followed_id
                WHERE f.created_at >= now() - interval '30 days'
                GROUP BY f.followed_id
            )
            SELECT e.id, 1 - (v.embedding <=> mine.embedding) AS cosine,
                   COALESCE(a.recent_activity, 0) AS recent_activity, NULL::timestamp AS created_at
            FROM eligible e
            LEFT JOIN user_vectors v ON v.user_id = e.id
            LEFT JOIN %s ON mine.user_id = :userId
            LEFT JOIN activity a ON a.id = e.id
            """.formatted(EligibleCandidates.PEOPLE, PROFILE), Map.of("userId", userId), Long.class, accept);
    }

    public void scoreGroups(Long userId, Consumer<Candidate<String>> accept) {
        scan("""
            WITH eligible AS (%s), activity AS (
                SELECT f.group_id AS id, count(*) AS recent_activity
                FROM group_follows f
                JOIN eligible e ON e.group_id = f.group_id
                WHERE f.created_at >= now() - interval '30 days'
                GROUP BY f.group_id
            )
            SELECT e.group_id AS id, 1 - (v.embedding <=> mine.embedding) AS cosine,
                   COALESCE(a.recent_activity, 0) AS recent_activity, NULL::timestamp AS created_at
            FROM eligible e
            LEFT JOIN group_vectors v ON v.group_id = e.group_id
            LEFT JOIN %s ON mine.user_id = :userId
            LEFT JOIN activity a ON a.id = e.group_id
            """.formatted(EligibleCandidates.GROUPS, PROFILE), Map.of("userId", userId), String.class, accept);
    }

    public void scorePosts(Long userId, boolean followedOnly, Consumer<Candidate<Long>> accept) {
        scan("""
            WITH eligible AS (%s), activity AS (
                SELECT l.post_id AS id, count(*) AS recent_activity
                FROM post_likes l
                JOIN eligible e ON e.id = l.post_id
                WHERE l.created_at >= localtimestamp - interval '30 days'
                GROUP BY l.post_id
            )
            SELECT e.id, 1 - (v.embedding <=> mine.embedding) AS cosine,
                   COALESCE(a.recent_activity, 0) AS recent_activity, e.created_at
            FROM eligible e
            LEFT JOIN post_vectors v ON v.post_id = e.id
            LEFT JOIN %s ON mine.user_id = :userId
            LEFT JOIN activity a ON a.id = e.id
            """.formatted(EligibleCandidates.POSTS, PROFILE),
            Map.of("userId", userId, "followedOnly", followedOnly), Long.class, accept);
    }

    private <I> void scan(String sql, Map<String, ?> parameters, Class<I> idType,
                          Consumer<Candidate<I>> accept) {
        candidates.execute(sql, parameters, statement -> {
            statement.setFetchSize(256);
            try (var rows = statement.executeQuery()) {
                while (rows.next()) {
                    accept.accept(new Candidate<>(rows.getObject("id", idType), rows.getObject("cosine", Double.class),
                            rows.getLong("recent_activity"), rows.getObject("created_at", LocalDateTime.class)));
                }
            }
            return null;
        });
    }
}
