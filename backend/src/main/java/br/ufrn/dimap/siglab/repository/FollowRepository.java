package br.ufrn.dimap.siglab.repository;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import java.util.List;

@Repository
public class FollowRepository {
    private final JdbcTemplate jdbc;
    public FollowRepository(JdbcTemplate jdbc) { this.jdbc = jdbc; }
    /** Seguidor com os dados necessários para receber notificações por e-mail. */
    public record Follower(Long id, String email, String name) {}
    public void researcher(Long follower, Long followed) {
        jdbc.update("""
            INSERT INTO researcher_follows(follower_id, followed_id)
            VALUES (?, ?)
            ON CONFLICT (follower_id, followed_id) DO NOTHING
            """, follower, followed);
    }

    public void group(Long follower, String groupId) {
        jdbc.update("""
            INSERT INTO group_follows(follower_id, group_id)
            VALUES (?, ?)
            ON CONFLICT DO NOTHING
            """, follower, groupId);
    }

    public void unfollowResearcher(Long follower, Long followed) {
        jdbc.update("DELETE FROM researcher_follows WHERE follower_id=? AND followed_id=?", follower, followed);
    }
    public void unfollowGroup(Long follower, String group) {
        jdbc.update("DELETE FROM group_follows WHERE follower_id=? AND group_id=?", follower, group);
    }
    public List<Long> researchers(Long follower) {
        return jdbc.queryForList("SELECT followed_id FROM researcher_follows WHERE follower_id=?", Long.class, follower);
    }
    public List<String> groups(Long follower) {
        return jdbc.queryForList("SELECT group_id FROM group_follows WHERE follower_id=?", String.class, follower);
    }
    /**
     * Lista quem segue um grupo de pesquisa, com os dados de contato do seguidor.
     *
     * @param groupId o identificador do grupo de pesquisa
     * @return a lista de seguidores do grupo
     */
    public List<Follower> groupFollowers(String groupId) {
        return jdbc.query("""
            SELECT u.id AS follower_id, u.email, u.name
            FROM group_follows f JOIN users u ON u.id=f.follower_id
            WHERE f.group_id=? ORDER BY u.id
            """, (rs, row) -> new Follower(rs.getLong("follower_id"), rs.getString("email"), rs.getString("name")),
                groupId);
    }
    /**
     * Lista quem segue um pesquisador, com os dados de contato do seguidor.
     *
     * @param followedId o identificador do pesquisador seguido
     * @return a lista de seguidores do pesquisador
     */
    public List<Follower> researcherFollowers(Long followedId) {
        return jdbc.query("""
            SELECT u.id AS follower_id, u.email, u.name
            FROM researcher_follows f JOIN users u ON u.id=f.follower_id
            WHERE f.followed_id=? ORDER BY u.id
            """, (rs, row) -> new Follower(rs.getLong("follower_id"), rs.getString("email"), rs.getString("name")), followedId);
    }
}
