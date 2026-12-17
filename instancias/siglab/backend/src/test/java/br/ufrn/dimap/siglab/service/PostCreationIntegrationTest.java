package br.ufrn.dimap.siglab.service;

import java.time.LocalDateTime;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

import static org.junit.jupiter.api.Assertions.assertNotNull;

@SpringBootTest
@Transactional
class PostCreationIntegrationTest {
    @Autowired JdbcTemplate jdbc;
    @Autowired PostService posts;

    @Test
    void publishingAsGroupLeaderStoresCreationTimestamp() {
        String email = "post-leader@example.org";
        String groupId = "post-creation-test";
        Long userId = jdbc.queryForObject("""
                INSERT INTO users (email, name, password) VALUES (?, 'Líder', 'test') RETURNING id
                """, Long.class, email);
        jdbc.update("INSERT INTO research_group (group_id, name) VALUES (?, 'Grupo de teste')", groupId);
        jdbc.update("INSERT INTO user_research_group (user_id, group_id, is_leader) VALUES (?, ?, true)",
                userId, groupId);

        var post = posts.create(groupId, email, "Publicação de teste", "Resumo", "Conteúdo",
                new String[0], "OUTROS", new String[0]);

        assertNotNull(post.getCreatedAt());
        assertNotNull(jdbc.queryForObject("SELECT created_at FROM posts WHERE id = ?",
                LocalDateTime.class, post.getId()));
    }
}
