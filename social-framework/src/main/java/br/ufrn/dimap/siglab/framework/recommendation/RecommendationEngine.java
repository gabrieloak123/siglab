package br.ufrn.dimap.siglab.framework.recommendation;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.OptionalLong;
import java.util.PriorityQueue;

public final class RecommendationEngine<C> {
    public record Ranked<C>(C candidate, OptionalLong score) {}

    private final int limit;
    private final RecommendationPolicy<C> policy;
    private final Comparator<Ranked<C>> bestFirst;
    private final PriorityQueue<Ranked<C>> selected;

    public RecommendationEngine(int limit, RecommendationPolicy<C> policy) {
        if (limit <= 0) throw new IllegalArgumentException("limit must be positive");
        this.limit = limit;
        this.policy = policy;
        this.bestFirst = (left, right) ->
                policy.compare(left.candidate(), left.score(), right.candidate(), right.score());
        this.selected = new PriorityQueue<>(bestFirst.reversed());
    }

    public void accept(C candidate, Map<String, Long> criteria, Ranked<C> after) {
        var ranked = new Ranked<>(candidate, policy.combine().apply(criteria));
        if (after != null && bestFirst.compare(ranked, after) <= 0) return;

        if (selected.size() < limit) {
            selected.add(ranked);
        } else if (bestFirst.compare(ranked, selected.element()) < 0) {
            selected.remove();
            selected.add(ranked);
        }
    }

    public List<Ranked<C>> results() {
        return selected.stream().sorted(bestFirst).toList();
    }
}
