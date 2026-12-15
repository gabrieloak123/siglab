package br.ufrn.dimap.siglab.framework.recommendation;

import java.util.List;

public interface SocialRecommendation {
    List<Long> people(Long userId);
    List<String> groups(Long userId);
    FeedPage<Long> posts(Long userId, boolean followedOnly, String cursor, int pageSize);

    default void onChange(RecommendationChange change) {}
}
