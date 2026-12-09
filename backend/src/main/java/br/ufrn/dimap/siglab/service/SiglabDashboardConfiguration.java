package br.ufrn.dimap.siglab.service;

import br.ufrn.dimap.siglab.fan.FanMembershipRepository;
import br.ufrn.dimap.siglab.fan.FanProfileDefinition;
import br.ufrn.dimap.siglab.model.GroupMetric;
import br.ufrn.dimap.siglab.model.Post;
import br.ufrn.dimap.siglab.model.User;
import br.ufrn.dimap.siglab.repository.PostRepository;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class SiglabDashboardConfiguration {

    @Bean
    GroupDashboardDefinition<Context> siglabDashboard(
            FanMembershipRepository memberships,
            FanProfileDefinition fanProfile,
            PostRepository posts
    ) {
        return new GroupDashboardDefinition<>(
                groupId -> loadContext(groupId, memberships, fanProfile, posts),
                List.of(
                        new GroupMetric<>("members", "Total de membros",
                                context -> new GroupMetric.Total(context.memberCount())),
                        new GroupMetric<>("posts-by-type", "Posts por tipo",
                                context -> new GroupMetric.Breakdown(context.postsByType())),
                        new GroupMetric<>("post-tags-cloud", "Tags dos posts",
                                context -> new GroupMetric.Breakdown(context.postTags())),
                        new GroupMetric<>("member-interests-cloud", "Interesses dos membros",
                                context -> new GroupMetric.Breakdown(context.memberInterests()))
                )
        );
    }

    private Context loadContext(
            String groupId,
            FanMembershipRepository memberships,
            FanProfileDefinition fanProfile,
            PostRepository posts
    ) {
        List<User> members = memberships.findUsersByGroupId(groupId);
        List<Post> groupPosts = posts.findByGroupIdOrderByCreatedAtDesc(groupId);
        return new Context(
                members.size(),
                countPostsByType(groupPosts),
                countTerms(groupPosts.stream().map(Post::getTags)),
                countTerms(members.stream().flatMap(u -> profileTopics(fanProfile, u.getId()))));
    }

    private Stream<String[]> profileTopics(FanProfileDefinition fanProfile, Long userId) {
        var snap = fanProfile.read(userId).orElse(null);
        if (snap == null) return Stream.<String[]>empty();
        java.util.LinkedHashSet<String> out = new java.util.LinkedHashSet<>();
        Object fav = snap.attributes().get("favorite_team");
        if (fav != null && !fav.toString().isBlank()) out.add(fav.toString().trim());
        String[] teams = (String[]) snap.attributes().get("followed_teams");
        if (teams != null) for (String s : teams) if (s != null && !s.isBlank()) out.add(s.trim());
        String[] leagues = (String[]) snap.attributes().get("followed_leagues");
        if (leagues != null) for (String s : leagues) if (s != null && !s.isBlank()) out.add(s.trim());
        return out.isEmpty() ? Stream.<String[]>empty() : Stream.<String[]>of(out.toArray(new String[0]));
    }

    private List<GroupMetric.Item> countPostsByType(List<Post> posts) {
        long articles = posts.stream()
                .filter(post -> "ARTIGO".equalsIgnoreCase(post.getPostType()))
                .count();
        return List.of(
                new GroupMetric.Item("ARTIGO", "Artigo", articles),
                new GroupMetric.Item("OUTROS", "Outros", posts.size() - articles));
    }

    private List<GroupMetric.Item> countTerms(Stream<String[]> termsBySource) {
        return termsBySource
                .filter(Objects::nonNull)
                .flatMap(terms -> Arrays.stream(terms)
                        .filter(Objects::nonNull)
                        .map(term -> term.strip().toLowerCase(Locale.ROOT))
                        .filter(term -> !term.isEmpty())
                        .distinct())
                .collect(Collectors.groupingBy(Function.identity(), Collectors.counting()))
                .entrySet().stream()
                .map(entry -> new GroupMetric.Item(entry.getKey(), entry.getKey(), entry.getValue()))
                .sorted(Comparator.comparingLong(GroupMetric.Item::value).reversed()
                        .thenComparing(GroupMetric.Item::label))
                .toList();
    }

    public record Context(
            long memberCount,
            List<GroupMetric.Item> postsByType,
            List<GroupMetric.Item> postTags,
            List<GroupMetric.Item> memberInterests
    ) {}
}
