package br.ufrn.dimap.books.recommendation;

import java.text.Normalizer;
import java.util.Arrays;
import java.util.Collection;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

final class FuzzyKeywordScore {
    private static final Pattern ACCENTS = Pattern.compile("\\p{M}+");
    private static final Pattern WORD_SEPARATOR = Pattern.compile("[^\\p{L}\\p{N}]+");

    private final Set<String> keywords;

    FuzzyKeywordScore(Collection<String> favorites) {
        this.keywords = wordsIn(favorites);
    }

    record Matches(int words, int exact, int fuzzy) {
        double coverage() {
            return words == 0 ? 0.0 : (exact + 0.5 * fuzzy) / words;
        }
    }

    Matches search(Collection<String> candidateFields) {
        Set<String> candidateWords = wordsIn(candidateFields);
        int exact = 0;
        int fuzzy = 0;

        for (String keyword : keywords) {
            if (candidateWords.contains(keyword)) {
                exact++;
            } else if (keyword.length() >= 4 && candidateWords.stream()
                    .anyMatch(word -> word.length() >= 4 && differsByOneEdit(keyword, word))) {
                fuzzy++;
            }
        }

        return new Matches(keywords.size(), exact, fuzzy);
    }

    private static Set<String> wordsIn(Collection<String> fields) {
        Set<String> words = new HashSet<>();

        for (String field : fields) {
            if (field == null) {
                continue;
            }

            String decomposed = Normalizer.normalize(
                    field.toLowerCase(Locale.ROOT), Normalizer.Form.NFD);
            String normalized = ACCENTS.matcher(decomposed).replaceAll("");
            words.addAll(Arrays.asList(WORD_SEPARATOR.split(normalized)));
        }

        words.remove("");
        return words;
    }

    private static boolean differsByOneEdit(String left, String right) {
        String shorter = left.length() <= right.length() ? left : right;
        String longer = left.length() <= right.length() ? right : left;
        int lengthDifference = longer.length() - shorter.length();

        if (lengthDifference > 1) {
            return false;
        }

        int mismatch = 0;
        while (mismatch < shorter.length()
                && shorter.charAt(mismatch) == longer.charAt(mismatch)) {
            mismatch++;
        }

        if (mismatch == shorter.length()) {
            return lengthDifference == 1;
        }

        int shorterSuffix = mismatch + (lengthDifference == 0 ? 1 : 0);
        return shorter.regionMatches(
                shorterSuffix, longer, mismatch + 1, shorter.length() - shorterSuffix);
    }
}
