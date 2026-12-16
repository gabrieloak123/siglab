package br.ufrn.dimap.siglab.service;

import br.ufrn.dimap.siglab.framework.recommendation.FeedPage;
import br.ufrn.dimap.siglab.framework.recommendation.RecommendationChange;
import br.ufrn.dimap.siglab.framework.recommendation.RecommendationEngine;
import br.ufrn.dimap.siglab.framework.recommendation.RecommendationEngine.Ranked;
import br.ufrn.dimap.siglab.framework.recommendation.RecommendationPolicy;
import br.ufrn.dimap.siglab.framework.recommendation.SocialRecommendation;
import br.ufrn.dimap.siglab.repository.VectorRepository;
import br.ufrn.dimap.siglab.repository.VectorRepository.Candidate;
import java.nio.charset.StandardCharsets;
import java.time.DateTimeException;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.OptionalLong;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
@ConditionalOnProperty(name = "app.recommendation.strategy", havingValue = "embedding", matchIfMissing = true)
@Transactional(readOnly = true)
public class EmbeddingSocialRecommendation implements SocialRecommendation {
    private static final int PEOPLE_LIMIT = 3;
    private static final int GROUP_LIMIT = 3;
    private static final long SCORE_SCALE = 1_000_000;
    private static final RecommendationPolicy<Candidate<Long>> PEOPLE_POLICY = policy(
            Comparator.comparing(Candidate<Long>::id));
    private static final RecommendationPolicy<Candidate<String>> GROUP_POLICY = policy(
            Comparator.comparing(Candidate<String>::id));
    private static final RecommendationPolicy<Candidate<Long>> FEED_POLICY = policy(
            Comparator.comparing(Candidate<Long>::createdAt, Comparator.nullsLast(Comparator.reverseOrder()))
                    .thenComparing(Candidate::id));

    private final VectorRepository vectors;
    private final IndexingQueue indexing;

    public EmbeddingSocialRecommendation(VectorRepository vectors, IndexingQueue indexing) {
        this.vectors = vectors;
        this.indexing = indexing;
    }

    @Override
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void onChange(RecommendationChange change) {
        switch (change.kind()) {
            case PROFILE_CHANGED -> indexing.enqueue("USER", change.targetId());
            case GROUP_CHANGED -> indexing.enqueue("GROUP", change.targetId());
            case POST_CREATED, POST_UPDATED -> indexing.enqueue("POST", change.targetId());
            case PROFILE_DELETED -> indexing.cancel("USER", change.targetId());
            case GROUP_DELETED -> indexing.cancel("GROUP", change.targetId());
            case POST_DELETED -> indexing.cancel("POST", change.targetId());
            case USER_FOLLOW_CHANGED, GROUP_FOLLOW_CHANGED, GROUP_MEMBERSHIP_CHANGED, POST_LIKE_CHANGED -> {
                // As consultas usam os vínculos e as curtidas já confirmados.
            }
        }
    }

    @Override
    public List<Long> people(Long userId) {
        var engine = new RecommendationEngine<>(PEOPLE_LIMIT, PEOPLE_POLICY);
        vectors.scorePeople(userId, candidate -> engine.accept(candidate, scores(candidate), null));
        return ids(engine.results());
    }

    @Override
    public List<String> groups(Long userId) {
        var engine = new RecommendationEngine<>(GROUP_LIMIT, GROUP_POLICY);
        vectors.scoreGroups(userId, candidate -> engine.accept(candidate, scores(candidate), null));
        return ids(engine.results());
    }

    @Override
    public FeedPage<Long> posts(Long userId, boolean followedOnly, String cursor, int pageSize) {
        if (pageSize <= 0 || pageSize == Integer.MAX_VALUE) {
            throw new IllegalArgumentException("Tamanho de página inválido.");
        }
        var after = decodeCursor(cursor, userId, followedOnly);
        var engine = new RecommendationEngine<>(pageSize + 1, FEED_POLICY);
        vectors.scorePosts(userId, followedOnly, candidate -> engine.accept(candidate, scores(candidate), after));
        var ranked = engine.results();
        if (ranked.size() <= pageSize) {
            return new FeedPage<>(ids(ranked), null);
        }
        return new FeedPage<>(ids(ranked.subList(0, pageSize)),
                encodeCursor(ranked.get(pageSize - 1), userId, followedOnly));
    }

    private static <I> List<I> ids(List<Ranked<Candidate<I>>> ranked) {
        return ranked.stream().map(row -> row.candidate().id()).toList();
    }

    private static <I> RecommendationPolicy<Candidate<I>> policy(Comparator<Candidate<I>> order) {
        return new RecommendationPolicy<>(EmbeddingSocialRecommendation::combineSearches, order, order);
    }

    private static Map<String, Long> scores(Candidate<?> candidate) {
        Double cosine = candidate.cosine();
        if (cosine == null || !Double.isFinite(cosine)) {
            return Map.of("recentActivity", candidate.recentActivity());
        }
        long similarity = Math.round(Math.clamp(cosine, 0.0, 1.0) * SCORE_SCALE);
        return Map.of("cosine", similarity, "recentActivity", candidate.recentActivity());
    }

    static OptionalLong combineSearches(Map<String, Long> criteria) {
        long cosine = criteria.getOrDefault("cosine", 0L);
        long activity = criteria.getOrDefault("recentActivity", 0L);
        long score = Math.round(0.8 * cosine
                + 0.2 * SCORE_SCALE * activity / (activity + 5.0));
        if (!criteria.containsKey("cosine") && activity == 0) {
            return OptionalLong.empty();
        }
        return OptionalLong.of(score);
    }

    private static String encodeCursor(Ranked<Candidate<Long>> rank, Long userId, boolean followedOnly) {
        var candidate = rank.candidate();
        String score = rank.score().isPresent() ? Long.toString(rank.score().getAsLong()) : "";
        String date = candidate.createdAt() == null ? "" : candidate.createdAt().toString();
        String payload = String.join("|", "1", userId.toString(), Boolean.toString(followedOnly),
                score, date, candidate.id().toString());
        return Base64.getUrlEncoder().withoutPadding().encodeToString(payload.getBytes(StandardCharsets.UTF_8));
    }

    private static Ranked<Candidate<Long>> decodeCursor(String cursor, Long userId, boolean followedOnly) {
        if (cursor == null) {
            return null;
        }

        try {
            if (cursor.length() > 256) {
                throw new IllegalArgumentException();
            }
            String payload = new String(Base64.getUrlDecoder().decode(cursor), StandardCharsets.UTF_8);
            String[] fields = payload.split("\\|", -1);
            if (fields.length != 6 || !"1".equals(fields[0]) || !userId.toString().equals(fields[1])
                    || !Boolean.toString(followedOnly).equals(fields[2])) {
                throw new IllegalArgumentException();
            }

            OptionalLong score = fields[3].isEmpty() ? OptionalLong.empty()
                    : OptionalLong.of(Long.parseLong(fields[3]));
            LocalDateTime date = fields[4].isEmpty() ? null : LocalDateTime.parse(fields[4]);
            return new Ranked<>(new Candidate<>(Long.parseLong(fields[5]), null, 0, date), score);
        } catch (IllegalArgumentException | DateTimeException ex) {
            throw new IllegalArgumentException("Cursor inválido para este feed.", ex);
        }
    }
}
