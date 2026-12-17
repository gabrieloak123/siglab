package br.ufrn.dimap.siglab.framework.recommendation;

public record RecommendationChange(Kind kind, String targetId, Long actorId) {
    public enum Kind {
        PROFILE_CHANGED, PROFILE_DELETED, GROUP_CHANGED, GROUP_DELETED,
        USER_FOLLOW_CHANGED, GROUP_FOLLOW_CHANGED, GROUP_MEMBERSHIP_CHANGED,
        POST_CREATED, POST_UPDATED, POST_DELETED, POST_LIKE_CHANGED
    }
}
