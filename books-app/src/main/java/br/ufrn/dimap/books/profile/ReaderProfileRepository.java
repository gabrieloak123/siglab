package br.ufrn.dimap.books.profile;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;

@Repository
class ReaderProfileRepository {
    record Favorites(List<Long> bookIds, List<Long> authorIds, List<String> genres) {}

    private final JdbcClient jdbc;

    ReaderProfileRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    Optional<Favorites> findFavorites(Long userId) {
        return jdbc.sql("""
                SELECT ARRAY(SELECT book_id FROM reader_favorite_books
                             WHERE reader_id = r.id ORDER BY book_id) AS books,
                       ARRAY(SELECT author_id FROM reader_favorite_authors
                             WHERE reader_id = r.id ORDER BY author_id) AS authors,
                       ARRAY(SELECT genre FROM reader_favorite_genres
                             WHERE reader_id = r.id ORDER BY genre) AS genres
                FROM readers r WHERE r.id = :id
                """)
                .param("id", userId)
                .query((row, index) -> new Favorites(
                        array(row, "books", Long.class), array(row, "authors", Long.class),
                        array(row, "genres", String.class)))
                .optional();
    }

    void lockAccount(Long userId) {
        jdbc.sql("SELECT id FROM readers WHERE id = :id FOR UPDATE")
                .param("id", userId).query(Long.class).optional()
                .orElseThrow(() -> new IllegalArgumentException("Leitor não encontrado."));
    }

    void replaceFavoriteBooks(Long userId, List<Long> ids) {
        requireCatalogIds("books", ids);
        replace("reader_favorite_books", "book_id", userId, ids);
    }

    void replaceFavoriteAuthors(Long userId, List<Long> ids) {
        requireCatalogIds("book_authors", ids);
        replace("reader_favorite_authors", "author_id", userId, ids);
    }

    void replaceFavoriteGenres(Long userId, List<String> genres) {
        replace("reader_favorite_genres", "genre", userId, genres);
    }

    private void requireCatalogIds(String table, List<Long> ids) {
        if (ids.isEmpty()) {
            return;
        }
        var found = jdbc.sql("SELECT id FROM " + table + " WHERE id IN (:ids) FOR KEY SHARE")
                .param("ids", ids).query(Long.class).list();
        if (found.size() != ids.size()) {
            throw new IllegalArgumentException("Um ou mais IDs favoritos não existem no catálogo.");
        }
    }

    private void replace(String table, String column, Long userId, List<?> values) {
        jdbc.sql("DELETE FROM " + table + " WHERE reader_id = :id")
                .param("id", userId).update();
        String insert = "INSERT INTO " + table + " (reader_id, " + column + ") VALUES (:id, :value)";
        for (Object value : values) {
            jdbc.sql(insert).param("id", userId).param("value", value).update();
        }
    }

    private static <T> List<T> array(ResultSet row, String column, Class<T> type) throws SQLException {
        var array = row.getArray(column);
        try {
            return Arrays.stream((Object[]) array.getArray()).map(type::cast).toList();
        } finally {
            array.free();
        }
    }
}
