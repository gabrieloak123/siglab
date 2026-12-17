package br.ufrn.dimap.siglab.service;

import br.ufrn.dimap.siglab.framework.recommendation.RecommendationChange;
import br.ufrn.dimap.siglab.framework.recommendation.RecommendationChangeListener;
import br.ufrn.dimap.siglab.framework.recommendation.SocialRecommendation;
import br.ufrn.dimap.siglab.integration.EmbeddingProvider;
import br.ufrn.dimap.siglab.integration.KeywordExtractor;
import br.ufrn.dimap.siglab.model.Post;
import br.ufrn.dimap.siglab.repository.PostRepository;
import br.ufrn.dimap.siglab.repository.UserRepository;
import br.ufrn.dimap.siglab.repository.VectorRepository;
import br.ufrn.dimap.siglab.research.ResearchProfileDefinition;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.SingleConnectionDataSource;
import org.springframework.transaction.annotation.EnableTransactionManagement;
import org.springframework.transaction.support.TransactionTemplate;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class RecommendationLifecycleTest {
    private SingleConnectionDataSource database;
    private TransactionTemplate transactions;

    @BeforeEach
    void connect() throws SQLException {
        var connection = DriverManager.getConnection(
                System.getenv().getOrDefault("SPRING_DATASOURCE_URL", "jdbc:postgresql://localhost:5433/siglab"),
                System.getenv().getOrDefault("SPRING_DATASOURCE_USERNAME", "siglab"),
                System.getenv().getOrDefault("SPRING_DATASOURCE_PASSWORD", ""));
        database = new SingleConnectionDataSource(connection, true);
        transactions = new TransactionTemplate(new DataSourceTransactionManager(database));
    }

    @AfterEach
    void closeDatabase() {
        if (database != null) database.destroy();
    }

    @Test
    void deliversOnlyAfterCommit() {
        var recommendation = mock(SocialRecommendation.class);
        var change = new RecommendationChange(RecommendationChange.Kind.POST_CREATED, "9", 1L);
        try (var context = new AnnotationConfigApplicationContext()) {
            context.register(TransactionConfiguration.class, RecommendationChangeListener.class);
            context.registerBean(SocialRecommendation.class, () -> recommendation);
            context.refresh();

            transactions.executeWithoutResult(status -> {
                context.publishEvent(change);
                status.setRollbackOnly();
            });
            verifyNoInteractions(recommendation);

            transactions.executeWithoutResult(status -> {
                context.publishEvent(change);
                verifyNoInteractions(recommendation);
            });
            verify(recommendation).onChange(change);
        }
    }

    @Test
    void generatesPostKeywordsWithoutUsingEmbeddings() {
        var jdbc = new JdbcTemplate(database);
        jdbc.execute("""
            CREATE TEMP TABLE indexing_jobs (
                entity_type text NOT NULL, entity_id text NOT NULL,
                version bigint DEFAULT 1, status text DEFAULT 'PENDING',
                attempts int DEFAULT 0, available_at timestamp DEFAULT now(),
                lease_until timestamp, PRIMARY KEY (entity_type, entity_id)
            )
            """);
        var posts = mock(PostRepository.class);
        var embeddings = mock(EmbeddingProvider.class);
        var vectors = mock(VectorRepository.class);
        var keywords = mock(KeywordExtractor.class);
        var post = Post.builder().id(9L).content("Texto do post").build();
        when(posts.findById(9L)).thenReturn(Optional.of(post));
        when(keywords.keywords("Texto do post")).thenReturn(new String[]{"IA", "Robótica", "Visão"});

        var queue = new IndexingQueue(jdbc, transactions, mock(UserRepository.class), posts,
                vectors, embeddings, keywords, mock(ResearchProfileDefinition.class), true);
        queue.enqueue("POST", "9");
        queue.processNext();

        assertArrayEquals(new String[]{"IA", "Robótica", "Visão"}, post.getKeywords());
        verify(posts).save(post);
        verifyNoInteractions(embeddings, vectors);
    }

    @EnableTransactionManagement
    static class TransactionConfiguration {}
}
