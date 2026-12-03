package br.ufrn.dimap.siglab.service;

import br.ufrn.dimap.siglab.integration.EmbeddingProvider;
import br.ufrn.dimap.siglab.repository.UserRepository;
import br.ufrn.dimap.siglab.repository.VectorRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.List;

/** Fila persistente: chamadas externas ocorrem fora das transações de domínio. */
@Service
public class IndexingQueue {
    private static final Logger log = LoggerFactory.getLogger(IndexingQueue.class);
    private final JdbcTemplate jdbc;
    private final TransactionTemplate transaction;
    private final UserRepository users;
    private final VectorRepository vectors;
    private final EmbeddingProvider embeddings;

    public IndexingQueue(JdbcTemplate jdbc, TransactionTemplate transaction, UserRepository users,
                         VectorRepository vectors, EmbeddingProvider embeddings) {
        this.jdbc = jdbc;
        this.transaction = transaction;
        this.users = users;
        this.vectors = vectors;
        this.embeddings = embeddings;
    }

    /** Agenda o vetor de perfil usado na recomendação de conferências. */
    public void enqueueProfile(Long userId) {
        jdbc.update("""
            INSERT INTO indexing_jobs(entity_type, entity_id) VALUES ('USER', ?)
            ON CONFLICT(entity_type, entity_id) DO UPDATE SET version=indexing_jobs.version+1,
              status='PENDING', attempts=0, available_at=now(), lease_until=NULL
            """, userId.toString());
        jdbc.update("DELETE FROM user_vectors WHERE user_id=?", userId);
    }

    /** Descobre dados legados e seeds sem vetor, sem reabrir trabalhos que falharam. */
    @Scheduled(initialDelayString = "${INDEX_DISCOVERY_INITIAL_DELAY_MS:30000}", fixedDelayString = "${INDEX_DISCOVERY_DELAY_MS:60000}")
    public void discoverMissing() {
        jdbc.update("""
            INSERT INTO indexing_jobs(entity_type, entity_id)
            SELECT 'USER', u.id::text FROM users u LEFT JOIN user_vectors v ON v.user_id=u.id
            WHERE v.user_id IS NULL AND cardinality(u.interest_areas)=3 ON CONFLICT DO NOTHING
            """);
    }

    private record Job(long userId, long version) {}

    @Scheduled(initialDelayString = "${INDEX_WORKER_INITIAL_DELAY_MS:35000}", fixedDelayString = "${INDEX_WORKER_DELAY_MS:1000}")
    public void processNext() {
        List<Job> jobs = jdbc.query("""
            UPDATE indexing_jobs SET status='PROCESSING', lease_until=now()+interval '5 minutes'
            WHERE (entity_type,entity_id) = (
              SELECT entity_type,entity_id FROM indexing_jobs
              WHERE entity_type='USER' AND ((status='PENDING' AND available_at<=now())
                  OR (status='PROCESSING' AND lease_until<now()))
              ORDER BY available_at,entity_type,entity_id FOR UPDATE SKIP LOCKED LIMIT 1
            ) RETURNING entity_id,version
            """, (rs, n) -> new Job(Long.parseLong(rs.getString(1)), rs.getLong(2)));
        if (jobs.isEmpty()) return;
        Job job = jobs.getFirst();
        try {
            float[] vector = users.findById(job.userId())
                    .map(user -> embeddings.embed(String.join(", ", user.getInterest_areas())))
                    .orElse(null);
            transaction.executeWithoutResult(status -> complete(job, vector));
        } catch (Exception ex) {
            log.warn("Falha ao indexar perfil {}", job.userId(), ex);
            jdbc.update("""
                UPDATE indexing_jobs SET attempts=attempts+1,
                  status=CASE WHEN attempts+1>=5 THEN 'ERROR' ELSE 'PENDING' END,
                  available_at=now()+(interval '30 seconds' * power(2, LEAST(attempts,4))), lease_until=NULL
                WHERE entity_type='USER' AND entity_id=? AND version=? AND status='PROCESSING'
                """, Long.toString(job.userId()), job.version());
        }
    }

    private void complete(Job job, float[] vector) {
        String entityId = Long.toString(job.userId());
        List<Long> versions = jdbc.queryForList("""
            SELECT version FROM indexing_jobs
            WHERE entity_type='USER' AND entity_id=? AND status='PROCESSING' FOR UPDATE
            """, Long.class, entityId);
        if (versions.isEmpty() || versions.getFirst() != job.version()) return;
        if (vector != null) vectors.user(job.userId(), vector);
        jdbc.update("DELETE FROM indexing_jobs WHERE entity_type='USER' AND entity_id=? AND version=?",
                entityId, job.version());
    }
}
