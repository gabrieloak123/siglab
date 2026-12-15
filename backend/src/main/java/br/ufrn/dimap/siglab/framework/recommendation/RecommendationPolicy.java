package br.ufrn.dimap.siglab.framework.recommendation;

import java.util.Comparator;
import java.util.Map;
import java.util.OptionalLong;
import java.util.function.Function;

public record RecommendationPolicy<C>(
        Function<Map<String, Long>, OptionalLong> combine,
        Comparator<C> tieBreak,
        Comparator<C> fillOrder
) {
    public int compare(C left, OptionalLong leftScore, C right, OptionalLong rightScore) {
        if (leftScore.isEmpty() && rightScore.isEmpty()) {
            return fillOrder.compare(left, right);
        }
        if (leftScore.isEmpty()) return 1;
        if (rightScore.isEmpty()) return -1;

        int byScore = Long.compare(rightScore.getAsLong(), leftScore.getAsLong());
        return byScore == 0 ? tieBreak.compare(left, right) : byScore;
    }
}
