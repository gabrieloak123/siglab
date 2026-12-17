package br.ufrn.dimap.books.dashboard;

import br.ufrn.dimap.siglab.model.GroupMetric;
import java.util.List;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class CompletedReadingRepository {
    private final JdbcClient jdbc;

    public CompletedReadingRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    boolean bookExists(long bookId) {
        return jdbc.sql("SELECT EXISTS (SELECT 1 FROM books WHERE id = :bookId)")
                .param("bookId", bookId).query(Boolean.class).single();
    }

    long requireMember(String email, String groupId) {
        return jdbc.sql("""
                SELECT m.reader_id
                FROM book_group_members m
                JOIN readers r ON r.id = m.reader_id
                WHERE r.email = :email AND m.group_id = :groupId
                """).param("email", email).param("groupId", groupId).query(Long.class)
                .optional().orElseThrow(() -> new org.springframework.security.access.AccessDeniedException(
                        "Apenas membros podem acessar as leituras do grupo."));
    }

    void add(String groupId, long readerId, long bookId) {
        jdbc.sql("""
                INSERT INTO completed_readings (group_id, reader_id, book_id)
                VALUES (:groupId, :readerId, :bookId)
                ON CONFLICT (group_id, reader_id, book_id) DO NOTHING
                """).param("groupId", groupId).param("readerId", readerId).param("bookId", bookId).update();
    }

    void remove(String groupId, long readerId, long bookId) {
        jdbc.sql("""
                DELETE FROM completed_readings
                WHERE group_id = :groupId AND reader_id = :readerId AND book_id = :bookId
                """).param("groupId", groupId).param("readerId", readerId).param("bookId", bookId).update();
    }

    GroupDashboardConfiguration.Context loadDashboard(String groupId) {
        List<GroupMetric.Item> byReader = items("""
                SELECT r.id::text AS id,
                       CASE WHEN m.reader_id IS NULL THEN r.name || ' (ex-integrante)' ELSE r.name END AS label,
                       COUNT(*) AS total
                FROM completed_readings c
                JOIN readers r ON r.id = c.reader_id
                LEFT JOIN book_group_members m ON m.group_id = c.group_id AND m.reader_id = c.reader_id
                WHERE c.group_id = :groupId
                GROUP BY r.id, r.name, m.reader_id
                ORDER BY total DESC, label, id
                """, groupId);
        List<GroupMetric.Item> byGenre = items("""
                SELECT b.primary_genre AS id, b.primary_genre AS label, COUNT(*) AS total
                FROM completed_readings c
                JOIN books b ON b.id = c.book_id
                WHERE c.group_id = :groupId
                GROUP BY b.primary_genre
                ORDER BY total DESC, label
                """, groupId);
        List<GroupMetric.Item> byBook = items("""
                SELECT b.id::text AS id, b.title AS label, COUNT(*) AS total
                FROM completed_readings c
                JOIN books b ON b.id = c.book_id
                WHERE c.group_id = :groupId
                GROUP BY b.id, b.title
                ORDER BY total DESC, label, id
                """, groupId);
        long total = byReader.stream().mapToLong(GroupMetric.Item::value).sum();
        return new GroupDashboardConfiguration.Context(total, byReader, byGenre, byBook);
    }

    private List<GroupMetric.Item> items(String sql, String groupId) {
        return jdbc.sql(sql).param("groupId", groupId)
                .query((row, index) -> new GroupMetric.Item(
                        row.getString("id"), row.getString("label"), row.getLong("total")))
                .list();
    }
}
