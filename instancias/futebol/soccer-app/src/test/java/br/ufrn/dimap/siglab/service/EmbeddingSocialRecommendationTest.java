package br.ufrn.dimap.siglab.service;

import br.ufrn.dimap.siglab.framework.recommendation.RecommendationChange;
import br.ufrn.dimap.siglab.repository.VectorRepository;
import br.ufrn.dimap.siglab.repository.VectorRepository.Candidate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.OptionalLong;
import java.util.function.Consumer;
import java.util.stream.LongStream;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

class EmbeddingSocialRecommendationTest {
    private final VectorRepository vectors = mock(VectorRepository.class);
    private final IndexingQueue indexing = mock(IndexingQueue.class);
    private final EmbeddingSocialRecommendation recommendation = new EmbeddingSocialRecommendation(vectors, indexing);


    @Test
    void distinguishesZeroFromMissingCosine() {
        assertEquals(OptionalLong.of(0), EmbeddingSocialRecommendation.combineSearches(
                Map.of("cosine", 0L, "recentActivity", 0L)));
        assertEquals(OptionalLong.empty(), EmbeddingSocialRecommendation.combineSearches(
                Map.of("recentActivity", 0L)));
    }

    @Test
    void updatesOnlyIndexesOwnedByTheEmbeddingStrategy() {
        recommendation.onChange(new RecommendationChange(RecommendationChange.Kind.PROFILE_CHANGED, "42", 42L));
        recommendation.onChange(new RecommendationChange(RecommendationChange.Kind.POST_DELETED, "11", 42L));
        recommendation.onChange(new RecommendationChange(RecommendationChange.Kind.POST_LIKE_CHANGED, "22", 42L));
        verify(indexing).enqueue("USER", "42");
        verify(indexing).cancel("POST", "11");
        verifyNoMoreInteractions(indexing);
    }

    @Test
    void combinesBothScoresBeforeApplyingIndependentSuggestionLimits() {
        doAnswer(call -> {
            Consumer<Candidate<Long>> accept = call.getArgument(1);
            accept.accept(new Candidate<>(1L, 0.70, 0, null));
            accept.accept(new Candidate<>(2L, 0.60, 5, null));
            accept.accept(new Candidate<>(3L, null, 0, null));
            accept.accept(new Candidate<>(4L, null, 0, null));
            return null;
        }).when(vectors).scorePeople(eq(42L), any());

        doAnswer(call -> {
            Consumer<Candidate<String>> accept = call.getArgument(1);
            accept.accept(new Candidate<>("a", null, 2, null));
            accept.accept(new Candidate<>("b", 1.0, 0, null));
            accept.accept(new Candidate<>("c", null, 0, null));
            accept.accept(new Candidate<>("d", null, 0, null));
            return null;
        }).when(vectors).scoreGroups(eq(42L), any());

        assertEquals(List.of(2L, 1L, 3L), recommendation.people(42L));
        assertEquals(List.of("b", "a", "c"), recommendation.groups(42L));
    }

    @Test
    void pagesFeedByCombinedScoreAndDateAndBindsCursorToMode() {
        doAnswer(call -> {
            Consumer<Candidate<Long>> accept = call.getArgument(2);
            LocalDateTime date = LocalDateTime.of(2026, 12, 16, 10, 0);
            for (long id = 1; id <= 21; id++) {
                accept.accept(new Candidate<>(id, 0.6, 0, date));
            }
            accept.accept(new Candidate<>(22L, 0.5, 10, date.minusDays(1)));
            return null;
        }).when(vectors).scorePosts(eq(42L), eq(true), any());

        var first = recommendation.posts(42L, true, null, 20);
        assertEquals(20, first.items().size());
        assertEquals(22L, first.items().getFirst());
        assertEquals(LongStream.rangeClosed(1, 19).boxed().toList(), first.items().subList(1, 20));
        assertNotNull(first.nextCursor());
        var last = recommendation.posts(42L, true, first.nextCursor(), 20);
        assertEquals(List.of(20L, 21L), last.items());
        assertNull(last.nextCursor());
        assertThrows(IllegalArgumentException.class,
                () -> recommendation.posts(42L, false, first.nextCursor(), 20));
        assertThrows(IllegalArgumentException.class,
                () -> recommendation.posts(43L, true, first.nextCursor(), 20));
    }
}
