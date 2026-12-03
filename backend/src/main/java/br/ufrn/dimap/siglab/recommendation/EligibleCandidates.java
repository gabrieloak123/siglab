package br.ufrn.dimap.siglab.recommendation;

public final class EligibleCandidates {
    private EligibleCandidates() {}

    public static final String PEOPLE = """
        SELECT u.id FROM users u
        WHERE u.id <> :userId
          AND NOT EXISTS (
              SELECT 1 FROM researcher_follows f
              WHERE f.follower_id = :userId AND f.followed_id = u.id)
        """;

    public static final String GROUPS = """
        SELECT g.group_id FROM research_group g
        WHERE NOT EXISTS (
            SELECT 1 FROM group_follows f
            WHERE f.follower_id = :userId AND f.group_id = g.group_id)
          AND NOT EXISTS (
            SELECT 1 FROM user_research_group member
            JOIN users u ON u.email = member.user_email
            WHERE u.id = :userId AND member.group_id = g.group_id)
        """;

    public static final String POSTS = """
        SELECT p.id, p.group_id, p.publisher_user_id, p.created_at FROM posts p
        WHERE NOT :followedOnly
           OR EXISTS (
               SELECT 1 FROM group_follows f
               WHERE f.follower_id = :userId AND f.group_id = p.group_id)
           OR EXISTS (
               SELECT 1 FROM researcher_follows f
               WHERE f.follower_id = :userId AND f.followed_id = p.publisher_user_id)
        """;
}
