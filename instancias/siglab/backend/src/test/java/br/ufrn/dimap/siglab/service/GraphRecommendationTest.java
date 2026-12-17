package br.ufrn.dimap.siglab.service;

import java.util.List;
import java.sql.DriverManager;
import java.sql.SQLException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.datasource.SingleConnectionDataSource;

import static org.junit.jupiter.api.Assertions.assertEquals;

class GraphRecommendationTest {
    private SingleConnectionDataSource database;
    private GraphRecommendation recommendation;

    @BeforeEach
    void seedGraph() throws SQLException {
        var connection = DriverManager.getConnection(
                System.getenv().getOrDefault("SPRING_DATASOURCE_URL", "jdbc:postgresql://localhost:5433/siglab"),
                System.getenv().getOrDefault("SPRING_DATASOURCE_USERNAME", "siglab"),
                System.getenv().getOrDefault("SPRING_DATASOURCE_PASSWORD", ""));
        database = new SingleConnectionDataSource(connection, true);
        connection.setAutoCommit(false);
        JdbcTemplate jdbc = new JdbcTemplate(database);
        recommendation = new GraphRecommendation(new NamedParameterJdbcTemplate(jdbc));
        jdbc.execute("""
            CREATE TEMP TABLE users (id bigint PRIMARY KEY, email text UNIQUE) ON COMMIT DROP;
            CREATE TEMP TABLE research_group (group_id text PRIMARY KEY) ON COMMIT DROP;
            CREATE TEMP TABLE user_research_group (
                user_id bigint, group_id text, PRIMARY KEY (user_id, group_id)
            ) ON COMMIT DROP;
            CREATE TEMP TABLE researcher_follows (
                follower_id bigint, followed_id bigint, created_at timestamptz,
                PRIMARY KEY (follower_id, followed_id)
            ) ON COMMIT DROP;
            CREATE TEMP TABLE group_follows (
                follower_id bigint, group_id text, created_at timestamptz,
                PRIMARY KEY (follower_id, group_id)
            ) ON COMMIT DROP;
            CREATE TEMP TABLE posts (
                id bigint PRIMARY KEY, group_id text, publisher_user_id bigint, created_at timestamptz
            ) ON COMMIT DROP;
            CREATE TEMP TABLE post_likes (
                user_id bigint, post_id bigint, PRIMARY KEY (user_id, post_id)
            ) ON COMMIT DROP;

            INSERT INTO users
            SELECT id, id || '@example.org' FROM generate_series(1, 8) AS ids(id);
            INSERT INTO research_group VALUES ('shared'), ('a'), ('b'), ('c'), ('d'), ('aa-old');
            INSERT INTO user_research_group VALUES
                (1, 'shared'), (4, 'shared'),
                (2, 'a'), (3, 'a'),
                (2, 'b'), (2, 'c');
            INSERT INTO researcher_follows VALUES
                (1, 2, now()), (1, 3, now()),
                (2, 4, now()), (3, 4, now()), (2, 5, now()),
                (7, 6, now()), (4, 7, now() - interval '31 days'), (4, 8, NULL);
            INSERT INTO group_follows VALUES
                (1, 'c', now()), (4, 'd', now()), (4, 'aa-old', now() - interval '31 days');
            INSERT INTO posts VALUES
                (101, 'c', 2, now() - interval '4 days'),
                (102, 'c', 4, now() - interval '3 days'),
                (103, 'd', 4, now() - interval '2 days'),
                (104, 'd', 7, now()), (105, 'd', 7, now());
            INSERT INTO post_likes VALUES (2, 101), (2, 103);
            """);
    }

    @AfterEach
    void closeDatabase() {
        if (database != null) {
            database.destroy();
        }
    }

    @Test
    void ranksPeopleByDistinctPathsAndFillsTheRemainingPlace() {
        assertEquals(List.of(4L, 5L, 6L), recommendation.people(1L));
    }

    @Test
    void recommendsMembersOfFollowedGroups() {
        var jdbc = new JdbcTemplate(database);
        jdbc.update("INSERT INTO user_research_group VALUES (8, 'd')");

        assertEquals(List.of(4L, 5L, 6L), recommendation.people(1L));

        jdbc.update("INSERT INTO group_follows VALUES (1, 'd', now())");

        assertEquals(List.of(4L, 5L, 8L), recommendation.people(1L));
    }

    @Test
    void ranksGroupsWithTheirOwnLimitAndExcludesJoinedAndFollowedGroups() {
        assertEquals(List.of("a", "b", "d"), recommendation.groups(1L));
    }

    @Test
    void ranksFeedByScoreThenDateThenId() {
        assertEquals(List.of(101L, 103L, 102L, 104L, 105L),
                recommendation.posts(1L, false, null, 20).items());
    }

    @Test
    void continuesAcrossTiedPostsAndRejectsCursorsFromAnotherFeed() {
        var first = recommendation.posts(1L, false, null, 4);
        assertEquals(List.of(101L, 103L, 102L, 104L), first.items());

        var second = recommendation.posts(1L, false, first.nextCursor(), 4);
        assertEquals(List.of(105L), second.items());
        org.junit.jupiter.api.Assertions.assertNull(second.nextCursor());
        org.junit.jupiter.api.Assertions.assertThrows(IllegalArgumentException.class,
                () -> recommendation.posts(1L, true, first.nextCursor(), 4));
        org.junit.jupiter.api.Assertions.assertThrows(IllegalArgumentException.class,
                () -> recommendation.posts(2L, false, first.nextCursor(), 4));
    }

    @Test
    void followedFeedRequiresFollowingTheAuthorOrGroup() {
        assertEquals(List.of(101L, 102L), recommendation.posts(1L, true, null, 20).items());
    }
}
