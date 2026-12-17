package br.ufrn.dimap.siglab.repository;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import java.util.List;

@Repository
public class FollowRepository {
    private final JdbcTemplate jdbc;
    public FollowRepository(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    /** Seguidor com os dados necessários para receber notificações por e-mail. */
    public record Follower(Long id, String email, String name, String[] interestAreas) {}

    public void user(Long follower, Long followed) {
        user(follower, followed, null);
    }

    public void user(Long follower, Long followed, String[] interestAreas) {
        jdbc.update("""
            INSERT INTO researcher_follows(follower_id, followed_id, interest_areas)
            VALUES (?, ?, ?)
            ON CONFLICT (follower_id, followed_id) DO UPDATE
              SET interest_areas = EXCLUDED.interest_areas, interest_embedding = NULL
            """, follower, followed, interestAreas);
    }

    public void user(Long follower, Long followed, String[] interestAreas, float[] interestEmbedding) {
        String literal = interestEmbedding == null ? null : br.ufrn.dimap.siglab.repository.VectorRepository.literal(interestEmbedding);
        jdbc.update("""
            INSERT INTO researcher_follows(follower_id, followed_id, interest_areas, interest_embedding)
            VALUES (?, ?, ?, ?::vector)
            ON CONFLICT (follower_id, followed_id) DO UPDATE
              SET interest_areas = EXCLUDED.interest_areas,
                  interest_embedding = EXCLUDED.interest_embedding
            """, follower, followed, interestAreas, literal);
    }

    public void group(Long follower, String groupId) {
        jdbc.update("""
            INSERT INTO group_follows(follower_id, group_id)
            VALUES (?, ?)
            ON CONFLICT DO NOTHING
            """, follower, groupId);
    }

    public void unfollowUser(Long follower, Long followed) {
        jdbc.update("DELETE FROM researcher_follows WHERE follower_id=? AND followed_id=?", follower, followed);
    }
    public void unfollowGroup(Long follower, String group) {
        jdbc.update("DELETE FROM group_follows WHERE follower_id=? AND group_id=?", follower, group);
    }
    public List<Long> users(Long follower) {
        return jdbc.queryForList("SELECT followed_id FROM researcher_follows WHERE follower_id=?", Long.class, follower);
    }
    public List<String> groups(Long follower) {
        return jdbc.queryForList("SELECT group_id FROM group_follows WHERE follower_id=?", String.class, follower);
    }

    public List<Follower> groupFollowers(String groupId) {
        return jdbc.query("""
            SELECT u.id AS follower_id, u.email, u.name, NULL::text[] AS interest_areas
            FROM group_follows f JOIN users u ON u.id=f.follower_id
            WHERE f.group_id=? ORDER BY u.id
            """, (rs, row) -> new Follower(rs.getLong("follower_id"), rs.getString("email"), rs.getString("name"),
                rs.getArray("interest_areas") == null ? null : (String[]) rs.getArray("interest_areas").getArray()),
                groupId);
    }

    public List<Follower> userFollowers(Long followedId) {
        return jdbc.query("""
            SELECT u.id AS follower_id, u.email, u.name, f.interest_areas
            FROM researcher_follows f JOIN users u ON u.id=f.follower_id
            WHERE f.followed_id=? ORDER BY u.id
            """, (rs, row) -> new Follower(rs.getLong("follower_id"), rs.getString("email"), rs.getString("name"),
                rs.getArray("interest_areas") == null ? null : (String[]) rs.getArray("interest_areas").getArray()), followedId);
    }
}
