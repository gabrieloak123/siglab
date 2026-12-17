package br.ufrn.dimap.siglab.framework.recommendation;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.annotation.EnableTransactionManagement;
import org.springframework.transaction.support.AbstractPlatformTransactionManager;
import org.springframework.transaction.support.DefaultTransactionStatus;
import org.springframework.transaction.support.TransactionTemplate;

import static org.junit.jupiter.api.Assertions.assertEquals;

class RecommendationChangeListenerTest {
    @Test
    void deliversOnlyCommittedChanges() {
        var changes = new ArrayList<RecommendationChange>();
        var change = new RecommendationChange(RecommendationChange.Kind.POST_UPDATED, "15", 9L);
        var transaction = new TransactionTemplate(new TestTransactions());

        try (var context = new AnnotationConfigApplicationContext()) {
            context.register(TransactionConfiguration.class, RecommendationChangeListener.class);
            context.registerBean(SocialRecommendation.class, () -> new SocialRecommendation() {
                @Override
                public List<Long> people(Long userId) { return List.of(); }

                @Override
                public List<String> groups(Long userId) { return List.of(); }

                @Override
                public FeedPage<Long> posts(Long userId, boolean followedOnly, String cursor, int pageSize) {
                    return new FeedPage<>(List.of(), null);
                }

                @Override
                public void onChange(RecommendationChange delivered) { changes.add(delivered); }
            });
            context.refresh();

            context.publishEvent(change);
            transaction.executeWithoutResult(status -> {
                context.publishEvent(change);
                status.setRollbackOnly();
            });
            assertEquals(List.of(), changes);

            transaction.executeWithoutResult(status -> {
                context.publishEvent(change);
                assertEquals(List.of(), changes);
            });
            assertEquals(List.of(change), changes);
        }
    }

    @EnableTransactionManagement
    static class TransactionConfiguration {}

    private static final class TestTransactions extends AbstractPlatformTransactionManager {
        @Override
        protected Object doGetTransaction() { return new Object(); }

        @Override
        protected void doBegin(Object transaction, TransactionDefinition definition) {}

        @Override
        protected void doCommit(DefaultTransactionStatus status) {}

        @Override
        protected void doRollback(DefaultTransactionStatus status) {}
    }
}
