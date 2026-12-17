package br.ufrn.dimap.siglab.framework.recommendation;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.OptionalLong;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class RecommendationEngineTest {
    @Test
    void combinesNamedCriteriaBeforeSelectingTheTopThree() {
        Comparator<Long> order = Comparator.naturalOrder();
        var policy = new RecommendationPolicy<>(scores -> OptionalLong.of(
                scores.get("commonConnections") + scores.get("sharedGroups")), order, order);
        var engine = new RecommendationEngine<>(3, policy);

        engine.accept(1L, Map.of("commonConnections", 8L, "sharedGroups", 0L), null);
        engine.accept(2L, Map.of("commonConnections", 7L, "sharedGroups", 0L), null);
        engine.accept(3L, Map.of("commonConnections", 6L, "sharedGroups", 0L), null);
        engine.accept(4L, Map.of("commonConnections", 5L, "sharedGroups", 5L), null);

        assertEquals(List.of(4L, 1L, 2L),
                engine.results().stream().map(RecommendationEngine.Ranked::candidate).toList());
    }

    @Test
    void ranksZeroAheadOfUnscoredCandidatesAndAppliesFillOrder() {
        Comparator<Long> ascending = Comparator.naturalOrder();
        var policy = new RecommendationPolicy<>(scores -> scores.containsKey("score")
                ? OptionalLong.of(scores.get("score")) : OptionalLong.empty(),
                ascending, ascending.reversed());
        var engine = new RecommendationEngine<>(2, policy);

        engine.accept(1L, Map.of(), null);
        engine.accept(2L, Map.of("score", 0L), null);
        engine.accept(3L, Map.of(), null);

        assertEquals(List.of(2L, 3L),
                engine.results().stream().map(RecommendationEngine.Ranked::candidate).toList());
    }
}
