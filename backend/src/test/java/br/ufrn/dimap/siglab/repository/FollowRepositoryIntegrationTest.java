package br.ufrn.dimap.siglab.repository;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;
import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@Transactional
class FollowRepositoryIntegrationTest {
    @Autowired JdbcTemplate jdbc;
    @Autowired FollowRepository follows;

    @Test void repeatedResearcherFollowKeepsTheOriginalTimestamp() {
        String suffix = UUID.randomUUID().toString();
        Long follower = jdbc.queryForObject("INSERT INTO users(name,email,password,verification_level) VALUES (?,?,?,'NAO_VERIFICADO') RETURNING id", Long.class,
                "Seguidor", "follower-" + suffix + "@example.org", "test");
        Long followed = jdbc.queryForObject("INSERT INTO users(name,email,password,verification_level) VALUES (?,?,?,'NAO_VERIFICADO') RETURNING id", Long.class,
                "Pesquisador", "followed-" + suffix + "@example.org", "test");
        jdbc.update("""
                INSERT INTO researcher_follows(follower_id, followed_id, created_at)
                VALUES (?, ?, now() - interval '31 days')
                """, follower, followed);
        OffsetDateTime createdAt = jdbc.queryForObject("""
                SELECT created_at FROM researcher_follows WHERE follower_id=? AND followed_id=?
                """, OffsetDateTime.class, follower, followed);

        follows.researcher(follower, followed);

        assertEquals(List.of(followed), follows.researchers(follower));
        assertEquals(createdAt, jdbc.queryForObject("""
                SELECT created_at FROM researcher_follows WHERE follower_id=? AND followed_id=?
                """, OffsetDateTime.class, follower, followed));
    }
}
