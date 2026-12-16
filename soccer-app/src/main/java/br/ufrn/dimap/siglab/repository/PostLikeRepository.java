package br.ufrn.dimap.siglab.repository;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class PostLikeRepository {
    private final JdbcTemplate jdbc;
    public PostLikeRepository(JdbcTemplate jdbc) { this.jdbc = jdbc; }
    public void like(Long userId, Long postId) {
        jdbc.update("INSERT INTO post_likes(user_id,post_id) VALUES (?,?) ON CONFLICT DO NOTHING", userId, postId);
    }
    public void unlike(Long userId, Long postId) {
        jdbc.update("DELETE FROM post_likes WHERE user_id=? AND post_id=?", userId, postId);
    }
    public boolean liked(Long userId, Long postId) {
        return Boolean.TRUE.equals(jdbc.queryForObject("SELECT EXISTS(SELECT 1 FROM post_likes WHERE user_id=? AND post_id=?)", Boolean.class, userId, postId));
    }
    public long count(Long postId) {
        Long count = jdbc.queryForObject("SELECT count(*) FROM post_likes WHERE post_id=?", Long.class, postId);
        return count == null ? 0 : count;
    }

    public java.util.Map<Long, Long> countsByGroup(String groupId) {
        return jdbc.query("""
            SELECT p.id, COUNT(pl.user_id) AS likes
            FROM posts p
            LEFT JOIN post_likes pl ON pl.post_id = p.id
            WHERE p.group_id = ?
            GROUP BY p.id
            """, rs -> {
                java.util.HashMap<Long, Long> out = new java.util.HashMap<>();
                while (rs.next()) out.put(rs.getLong("id"), rs.getLong("likes"));
                return out;
            }, groupId);
    }
}
