package br.ufrn.dimap.siglab.repository;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import java.util.List;

@Repository
public class FollowRepository {
    private final JdbcTemplate jdbc;
    public FollowRepository(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    /** Seguidor com os dados necessários para receber notificações por e-mail. */
    public record Follower(Long id, String email, String name, String[] topics) {}

    public void user(Long follower, Long followed) {
        user(follower, followed, null, null, null);
    }

    public void user(Long follower, Long followed, String[] followedTeams, String[] followedLeagues, float[] followEmbedding) {
        String literal = followEmbedding == null ? null : br.ufrn.dimap.siglab.repository.VectorRepository.literal(followEmbedding);
        jdbc.update("""
            INSERT INTO user_follows(follower_id, followed_id, followed_teams, followed_leagues, follow_embedding)
            VALUES (?, ?, ?, ?, ?::vector)
            ON CONFLICT (follower_id, followed_id) DO UPDATE
              SET followed_teams = EXCLUDED.followed_teams,
                  followed_leagues = EXCLUDED.followed_leagues,
                  follow_embedding = EXCLUDED.follow_embedding
            """, follower, followed, followedTeams, followedLeagues, literal);
    }

    public void group(Long follower, String groupId) {
        jdbc.update("""
            INSERT INTO group_follows(follower_id, group_id)
            VALUES (?, ?)
            ON CONFLICT DO NOTHING
            """, follower, groupId);
    }

    public void unfollowUser(Long follower, Long followed) {
        jdbc.update("DELETE FROM user_follows WHERE follower_id=? AND followed_id=?", follower, followed);
    }
    public void unfollowGroup(Long follower, String group) {
        jdbc.update("DELETE FROM group_follows WHERE follower_id=? AND group_id=?", follower, group);
    }
    public List<Long> users(Long follower) {
        return jdbc.queryForList("SELECT followed_id FROM user_follows WHERE follower_id=?", Long.class, follower);
    }
    public List<String> groups(Long follower) {
        return jdbc.queryForList("SELECT group_id FROM group_follows WHERE follower_id=?", String.class, follower);
    }

    public List<Follower> groupFollowers(String groupId) {
        return jdbc.query("""
            SELECT u.id AS follower_id, u.email, u.name, NULL::text[] AS topics
            FROM group_follows f JOIN users u ON u.id=f.follower_id
            WHERE f.group_id=? ORDER BY u.id
            """, (rs, row) -> new Follower(rs.getLong("follower_id"), rs.getString("email"), rs.getString("name"),
                rs.getArray("topics") == null ? null : (String[]) rs.getArray("topics").getArray()),
                groupId);
    }

    public List<Follower> userFollowers(Long followedId) {
        return jdbc.query("""
            SELECT u.id AS follower_id, u.email, u.name,
                   array_remove(array_cat(COALESCE(f.followed_teams, ARRAY[]::text[]), COALESCE(f.followed_leagues, ARRAY[]::text[])), NULL) AS topics
            FROM user_follows f JOIN users u ON u.id=f.follower_id
            WHERE f.followed_id=? ORDER BY u.id
            """, (rs, row) -> new Follower(rs.getLong("follower_id"), rs.getString("email"), rs.getString("name"),
                rs.getArray("topics") == null ? null : (String[]) rs.getArray("topics").getArray()), followedId);
    }

    public record GroupFollower(Long id, String name, java.time.OffsetDateTime followedAt) {}

    public List<GroupFollower> recentGroupFollowers(String groupId, int limit) {
        return jdbc.query("""
            SELECT u.id, u.name, f.created_at
            FROM group_follows f JOIN users u ON u.id = f.follower_id
            WHERE f.group_id = ?
            ORDER BY f.created_at DESC NULLS LAST, u.id DESC
            LIMIT ?
            """, (rs, row) -> new GroupFollower(rs.getLong("id"), rs.getString("name"),
                rs.getObject("created_at", java.time.OffsetDateTime.class)), groupId, limit);
    }
}
