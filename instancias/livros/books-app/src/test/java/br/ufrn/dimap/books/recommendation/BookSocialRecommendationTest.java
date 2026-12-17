package br.ufrn.dimap.books.recommendation;

import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BookSocialRecommendationTest {
    @Test
    void balancedCoverageWinsWithTheSameNumberOfMatches() {
        long balanced = BookSocialRecommendation.combineSearches(Map.of(
                "worksWords", 10L, "worksExact", 0L, "worksFuzzy", 5L,
                "genreWords", 10L, "genreExact", 0L, "genreFuzzy", 5L
        )).orElseThrow();

        long concentrated = BookSocialRecommendation.combineSearches(Map.of(
                "worksWords", 10L, "worksExact", 0L, "worksFuzzy", 9L,
                "genreWords", 10L, "genreExact", 0L, "genreFuzzy", 1L
        )).orElseThrow();

        assertEquals(250_000L, balanced);
        assertEquals(170_000L, concentrated);
        assertTrue(balanced > concentrated);
    }
}
