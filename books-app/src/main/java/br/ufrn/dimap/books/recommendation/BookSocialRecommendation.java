package br.ufrn.dimap.books.recommendation;

import br.ufrn.dimap.siglab.framework.recommendation.FeedPage;
import br.ufrn.dimap.siglab.framework.recommendation.RecommendationEngine;
import br.ufrn.dimap.siglab.framework.recommendation.RecommendationEngine.Ranked;
import br.ufrn.dimap.siglab.framework.recommendation.RecommendationPolicy;
import br.ufrn.dimap.siglab.framework.recommendation.SocialRecommendation;

import java.nio.charset.StandardCharsets;
import java.time.DateTimeException;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.OptionalLong;
import java.util.function.Consumer;

public final class BookSocialRecommendation implements SocialRecommendation {
    private static final int SUGGESTION_LIMIT = 3;
    private static final long COVERAGE_SCALE = 1_000_000L;
    private static final String CURSOR_VERSION = "2";

    private static final RecommendationPolicy<Candidate<Long>> NUMERIC_ID_POLICY = policy();
    private static final RecommendationPolicy<Candidate<String>> GROUP_POLICY = policy();

    private final CandidateSource source;

    public BookSocialRecommendation(CandidateSource source) {
        this.source = source;
    }

    @Override
    public List<Long> people(Long userId) {
        var searches = new Searches(source.favorites(userId));
        var engine = new RecommendationEngine<>(SUGGESTION_LIMIT, NUMERIC_ID_POLICY);

        source.forEachEligiblePerson(userId,
                candidate -> engine.accept(candidate, searches.criteria(candidate), null));

        return engine.results().stream().map(rank -> rank.candidate().id()).toList();
    }

    @Override
    public List<String> groups(Long userId) {
        var searches = new Searches(source.favorites(userId));
        var engine = new RecommendationEngine<>(SUGGESTION_LIMIT, GROUP_POLICY);

        source.forEachEligibleGroup(userId,
                candidate -> engine.accept(candidate, searches.criteria(candidate), null));

        return engine.results().stream().map(rank -> rank.candidate().id()).toList();
    }

    @Override
    public FeedPage<Long> posts(Long userId, boolean followedOnly, String cursor, int pageSize) {
        if (pageSize <= 0 || pageSize == Integer.MAX_VALUE) {
            throw new IllegalArgumentException("Tamanho de página inválido.");
        }

        var after = decodeCursor(cursor, userId, followedOnly);
        var searches = new Searches(source.favorites(userId));
        var engine = new RecommendationEngine<>(pageSize + 1, NUMERIC_ID_POLICY);

        source.forEachEligiblePost(userId, followedOnly,
                candidate -> engine.accept(candidate, searches.criteria(candidate), after));

        var ranked = engine.results();
        String nextCursor = ranked.size() > pageSize
                ? encodeCursor(ranked.get(pageSize - 1), userId, followedOnly)
                : null;
        List<Long> ids = ranked.stream()
                .limit(pageSize)
                .map(rank -> rank.candidate().id())
                .toList();

        return new FeedPage<>(ids, nextCursor);
    }

    private record Searches(FuzzyKeywordScore worksAndAuthors, FuzzyKeywordScore genres) {
        Searches(BookCandidateSource.Favorites favorites) {
            this(new FuzzyKeywordScore(favorites.worksAndAuthors()),
                    new FuzzyKeywordScore(favorites.genres()));
        }

        Map<String, Long> criteria(Candidate<?> candidate) {
            var works = worksAndAuthors.search(candidate.worksAndAuthorsFields());
            var genre = genres.search(candidate.genreFields());

            return Map.of(
                    "worksWords", (long) works.words(),
                    "worksExact", (long) works.exact(),
                    "worksFuzzy", (long) works.fuzzy(),
                    "genreWords", (long) genre.words(),
                    "genreExact", (long) genre.exact(),
                    "genreFuzzy", (long) genre.fuzzy());
        }
    }

    static OptionalLong combineSearches(Map<String, Long> criteria) {
        var works = matches(criteria, "works");
        var genres = matches(criteria, "genre");
        long exact = (long) works.exact() + genres.exact();
        long fuzzy = (long) works.fuzzy() + genres.fuzzy();

        if (exact == 0 && fuzzy == 0) {
            return OptionalLong.empty();
        }

        double a = works.coverage();
        double b = genres.coverage();
        double coverage;

        if (works.words() == 0 || genres.words() == 0) {
            coverage = a + b;
        } else {
            double arithmetic = (a + b) / 2.0;
            double harmonic = 2.0 * a * b / (a + b);
            coverage = (arithmetic + harmonic) / 2.0;
        }

        return OptionalLong.of(exact * (COVERAGE_SCALE + 1)
                + Math.round(coverage * COVERAGE_SCALE));
    }

    private static FuzzyKeywordScore.Matches matches(Map<String, Long> criteria, String prefix) {
        return new FuzzyKeywordScore.Matches(
                Math.toIntExact(criteria.get(prefix + "Words")),
                Math.toIntExact(criteria.get(prefix + "Exact")),
                Math.toIntExact(criteria.get(prefix + "Fuzzy")));
    }

    private static <I extends Comparable<? super I>> RecommendationPolicy<Candidate<I>> policy() {
        Comparator<Candidate<I>> mostRecentFirst = Comparator
                .comparing(Candidate<I>::date, Comparator.nullsLast(Comparator.reverseOrder()))
                .thenComparing(Candidate::id);

        return new RecommendationPolicy<>(
                BookSocialRecommendation::combineSearches, mostRecentFirst, mostRecentFirst);
    }

    private static String encodeCursor(
            Ranked<Candidate<Long>> rank, Long userId, boolean followedOnly) {
        Candidate<Long> post = rank.candidate();
        String score = rank.score().isPresent() ? Long.toString(rank.score().getAsLong()) : "";
        String date = post.date() == null ? "" : post.date().toString();
        String payload = String.join("|", CURSOR_VERSION, userId.toString(), Boolean.toString(followedOnly),
                score, date, post.id().toString());
        return Base64.getUrlEncoder().withoutPadding()
                .encodeToString(payload.getBytes(StandardCharsets.UTF_8));
    }

    private static Ranked<Candidate<Long>> decodeCursor(
            String cursor, Long userId, boolean followedOnly) {
        if (cursor == null) {
            return null;
        }

        try {
            if (cursor.length() > 256) {
                throw new IllegalArgumentException();
            }

            String payload = new String(Base64.getUrlDecoder().decode(cursor), StandardCharsets.UTF_8);
            String[] fields = payload.split("\\|", -1);
            if (fields.length != 6 || !CURSOR_VERSION.equals(fields[0])
                    || !fields[1].equals(userId.toString())
                    || !fields[2].equals(Boolean.toString(followedOnly))) {
                throw new IllegalArgumentException();
            }

            OptionalLong score = fields[3].isEmpty()
                    ? OptionalLong.empty()
                    : OptionalLong.of(Long.parseLong(fields[3]));
            LocalDateTime date = fields[4].isEmpty() ? null : LocalDateTime.parse(fields[4]);
            var post = new Candidate<>(Long.parseLong(fields[5]), date, List.of(), List.of());

            return new Ranked<>(post, score);
        } catch (IllegalArgumentException | DateTimeException ex) {
            throw new IllegalArgumentException("Cursor inválido para este feed.", ex);
        }
    }

    public record Candidate<I>(I id, LocalDateTime date, List<String> worksAndAuthorsFields, List<String> genreFields) {}

    public interface CandidateSource {
        BookCandidateSource.Favorites favorites(Long userId);

        void forEachEligiblePerson(Long userId, Consumer<Candidate<Long>> accept);

        void forEachEligibleGroup(Long userId, Consumer<Candidate<String>> accept);

        void forEachEligiblePost(
                Long userId, boolean followedOnly, Consumer<Candidate<Long>> accept);
    }
}
