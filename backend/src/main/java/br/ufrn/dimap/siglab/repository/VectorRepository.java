package br.ufrn.dimap.siglab.repository;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class VectorRepository {
    private final JdbcTemplate jdbc;
    public VectorRepository(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    public static String literal(float[] vector) {
        if (vector == null || vector.length != 1024) throw new IllegalArgumentException("Vetor deve ter 1024 dimensões.");
        StringBuilder out = new StringBuilder("[");
        for (int i = 0; i < vector.length; i++) {
            if (!Float.isFinite(vector[i])) throw new IllegalArgumentException("Vetor contém valor não finito.");
            if (i > 0) out.append(',');
            out.append(vector[i]);
        }
        return out.append(']').toString();
    }

    public void user(Long id, float[] vector) {
        jdbc.update("INSERT INTO user_vectors(user_id, embedding) VALUES (?, ?::vector) ON CONFLICT(user_id) DO UPDATE SET embedding=EXCLUDED.embedding", id, literal(vector));
    }
}
