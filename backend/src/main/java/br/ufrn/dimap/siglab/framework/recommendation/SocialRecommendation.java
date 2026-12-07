package br.ufrn.dimap.siglab.framework.recommendation;

import java.util.List;

public interface SocialRecommendation {
    List<Long> people(Long userId);
    List<String> groups(Long userId);
    List<Long> posts(Long userId, boolean followedOnly);
}
