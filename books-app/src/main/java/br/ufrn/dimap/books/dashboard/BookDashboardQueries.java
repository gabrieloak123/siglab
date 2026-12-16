package br.ufrn.dimap.books.dashboard;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
class BookDashboardQueries {
    private static final String COMPLETED_READINGS = """
            SELECT r.id AS reader_id, r.name AS reader_name,
                   b.id AS book_id, b.title, b.primary_genre,
                   m.reader_id IS NOT NULL AS current_member
            FROM completed_readings c
            JOIN readers r ON r.id = c.reader_id
            JOIN books b ON b.id = c.book_id
            LEFT JOIN book_group_members m
                   ON m.group_id = c.group_id AND m.reader_id = c.reader_id
            WHERE c.group_id = :groupId
            """;

    private final JdbcClient jdbc;

    BookDashboardQueries(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    List<Reading> completedReadings(String groupId) {
        return jdbc.sql(COMPLETED_READINGS)
                .param("groupId", groupId)
                .query((row, index) -> new Reading(
                        row.getLong("reader_id"), row.getString("reader_name"),
                        row.getBoolean("current_member"), row.getLong("book_id"),
                        row.getString("title"), row.getString("primary_genre")))
                .list();
    }

    record Reading(long readerId, String readerName, boolean currentMember,
                   long bookId, String title, String genre) {}
}
