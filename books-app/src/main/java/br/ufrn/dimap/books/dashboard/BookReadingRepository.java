package br.ufrn.dimap.books.dashboard;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import java.util.Map;
import java.util.Optional;

@Repository
class BookReadingRepository {
    private final JdbcClient jdbc;

    BookReadingRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    Optional<Long> readerId(String email, boolean lock) {
        String sql = "SELECT id FROM readers WHERE email = :email";
        return jdbc.sql(lock ? sql + " FOR KEY SHARE" : sql)
                .param("email", email).query(Long.class).optional();
    }

    boolean lockGroup(String groupId) {
        return jdbc.sql("SELECT id FROM book_groups WHERE id = :group FOR SHARE")
                .param("group", groupId).query(String.class).optional().isPresent();
    }

    boolean lockBook(Long bookId) {
        return jdbc.sql("SELECT id FROM books WHERE id = :book FOR KEY SHARE")
                .param("book", bookId).query(Long.class).optional().isPresent();
    }

    void record(String groupId, Long readerId, Long bookId) {
        jdbc.sql("""
                INSERT INTO completed_readings (group_id, reader_id, book_id)
                VALUES (:group, :reader, :book)
                ON CONFLICT (group_id, reader_id, book_id) DO NOTHING
                """)
                .params(Map.of("group", groupId, "reader", readerId, "book", bookId))
                .update();
    }

    void remove(String groupId, Long readerId, Long bookId) {
        jdbc.sql("""
                DELETE FROM completed_readings
                WHERE group_id = :group AND reader_id = :reader AND book_id = :book
                """)
                .params(Map.of("group", groupId, "reader", readerId, "book", bookId))
                .update();
    }
}
