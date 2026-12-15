package br.ufrn.dimap.books.recommendation;

import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

import java.sql.Array;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

@Repository
class JdbcBookCandidateQueries implements BookCandidateSource.Queries {
    private static final String FAVORITE_FIELDS = """
            ARRAY(
                SELECT b.title
                FROM reader_favorite_books f
                JOIN books b ON b.id = f.book_id
                WHERE f.reader_id = r.id
            ) AS titles,
            ARRAY(
                SELECT a.name
                FROM reader_favorite_authors f
                JOIN book_authors a ON a.id = f.author_id
                WHERE f.reader_id = r.id
            ) AS authors,
            ARRAY(
                SELECT f.genre
                FROM reader_favorite_genres f
                WHERE f.reader_id = r.id
            ) AS genres
            """;

    private static final String FAVORITES = """
            SELECT %s
            FROM readers r
            WHERE r.id = :userId
            """.formatted(FAVORITE_FIELDS);

    private static final String PEOPLE = """
            SELECT r.id, %s,
                   COALESCE((
                       SELECT MAX(p.created_at)
                       FROM posts p
                       WHERE p.publisher_user_id = r.id
                   ), r.created_at) AS activity_at
            FROM readers r
            WHERE r.id <> :userId
              AND NOT EXISTS (
                  SELECT 1
                  FROM reader_follows f
                  WHERE f.follower_id = :userId
                    AND f.followed_id = r.id
              )
            """.formatted(FAVORITE_FIELDS);

    private static final String GROUPS = """
            SELECT g.id, g.name, g.description,
                   COALESCE((
                       SELECT MAX(p.created_at)
                       FROM posts p
                       WHERE p.group_id = g.id
                   ), g.created_at) AS activity_at
            FROM book_groups g
            WHERE NOT EXISTS (
                SELECT 1
                FROM group_follows f
                WHERE f.follower_id = :userId
                  AND f.group_id = g.id
            )
              AND NOT EXISTS (
                  SELECT 1
                  FROM book_group_members m
                  WHERE m.reader_id = :userId
                    AND m.group_id = g.id
              )
            """;

    private static final String POSTS = """
            SELECT p.id, p.created_at, p.title, p.tags
            FROM posts p
            WHERE NOT :followedOnly
               OR EXISTS (
                   SELECT 1 FROM group_follows f
                   WHERE f.follower_id = :userId AND f.group_id = p.group_id)
               OR EXISTS (
                   SELECT 1 FROM reader_follows f
                   WHERE f.follower_id = :userId AND f.followed_id = p.publisher_user_id)
            """;

    private final NamedParameterJdbcTemplate jdbc;

    JdbcBookCandidateQueries(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public BookCandidateSource.Favorites favorites(Long userId) {
        return jdbc.queryForObject(
                FAVORITES, Map.of("userId", userId),
                (row, index) -> readFavorites(row));
    }

    @Override
    public Stream<BookCandidateSource.PersonRow> eligiblePeople(Long userId) {
        return jdbc.queryForStream(
                PEOPLE, Map.of("userId", userId),
                (row, index) -> new BookCandidateSource.PersonRow(
                        row.getLong("id"),
                        row.getObject("activity_at", LocalDateTime.class),
                        readFavorites(row)));
    }

    @Override
    public Stream<BookCandidateSource.GroupRow> eligibleGroups(Long userId) {
        return jdbc.queryForStream(
                GROUPS, Map.of("userId", userId),
                (row, index) -> new BookCandidateSource.GroupRow(
                        row.getString("id"),
                        row.getObject("activity_at", LocalDateTime.class),
                        row.getString("name"),
                        row.getString("description")));
    }

    @Override
    public Stream<BookCandidateSource.PostRow> eligiblePosts(Long userId, boolean followedOnly) {
        return jdbc.queryForStream(
                POSTS,
                Map.of("userId", userId, "followedOnly", followedOnly),
                (row, index) -> new BookCandidateSource.PostRow(
                        row.getLong("id"),
                        row.getObject("created_at", LocalDateTime.class),
                        row.getString("title"),
                        readTextArray(row, "tags")));
    }

    private static BookCandidateSource.Favorites readFavorites(ResultSet row) throws SQLException {
        return new BookCandidateSource.Favorites(
                readTextArray(row, "titles"),
                readTextArray(row, "authors"),
                readTextArray(row, "genres"));
    }

    private static List<String> readTextArray(ResultSet row, String column) throws SQLException {
        Array values = row.getArray(column);
        if (values == null) {
            return List.of();
        }

        try {
            return Arrays.asList((String[]) values.getArray());
        } finally {
            values.free();
        }
    }
}
