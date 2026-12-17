package br.ufrn.dimap.siglab.service;

import br.ufrn.dimap.siglab.fan.FanMembershipRepository;
import br.ufrn.dimap.siglab.fan.FanProfileDefinition;
import br.ufrn.dimap.siglab.model.GroupMetric;
import br.ufrn.dimap.siglab.model.Post;
import br.ufrn.dimap.siglab.model.User;
import br.ufrn.dimap.siglab.repository.FollowRepository;
import br.ufrn.dimap.siglab.repository.PostLikeRepository;
import br.ufrn.dimap.siglab.repository.PostRepository;
import java.util.Arrays;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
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
            PostRepository posts,
            FollowRepository follows,
            PostLikeRepository likes
    ) {
        return new GroupDashboardDefinition<>(
                groupId -> loadContext(groupId, memberships, fanProfile, posts, follows, likes),
                List.of(
                        new GroupMetric<>("members", "Total de membros",
                                context -> new GroupMetric.Total(context.memberCount())),
                        new GroupMetric<>("recent-followers", "Últimos seguidores do grupo",
                                context -> new GroupMetric.Breakdown(context.recentFollowers())),
                        new GroupMetric<>("top-tags-by-likes", "Top tags (por curtidas)",
                                context -> new GroupMetric.Breakdown(context.topTagsByLikes())),
                        new GroupMetric<>("member-interests-cloud", "Interesses dos membros",
                                context -> new GroupMetric.Breakdown(context.memberInterests()))
                )
        );
    }

    private Context loadContext(
            String groupId,
            FanMembershipRepository memberships,
            FanProfileDefinition fanProfile,
            PostRepository posts,
            FollowRepository follows,
            PostLikeRepository likes
    ) {
        List<User> members = memberships.findUsersByGroupId(groupId);
        List<Post> groupPosts = posts.findByGroupIdOrderByCreatedAtDesc(groupId);
        Map<Long, Long> likesByPost = likes.countsByGroup(groupId);
        List<GroupMetric.Item> recentFollowers = follows.recentGroupFollowers(groupId, 5).stream()
                .map(f -> new GroupMetric.Item(String.valueOf(f.id()), f.name(), 0))
                .toList();
        return new Context(
                members.size(),
                recentFollowers,
                topTagsByLikes(groupPosts, likesByPost),
                countTerms(members.stream().flatMap(u -> profileTopics(fanProfile, u.getId()))));
    }

    private List<GroupMetric.Item> topTagsByLikes(List<Post> posts, Map<Long, Long> likesByPost) {
        Map<String, Long> totals = new LinkedHashMap<>();
        for (Post post : posts) {
            if (post.getTags() == null) continue;
            long postLikes = likesByPost.getOrDefault(post.getId(), 0L);
            // deduplica a tag dentro do mesmo post; soma as curtidas do post na tag
            Arrays.stream(post.getTags())
                    .filter(Objects::nonNull)
                    .map(t -> t.strip().toLowerCase(Locale.ROOT))
                    .filter(t -> !t.isEmpty())
                    .distinct()
                    .forEach(tag -> totals.merge(tag, postLikes, Long::sum));
        }
        return totals.entrySet().stream()
                .map(e -> new GroupMetric.Item(e.getKey(), e.getKey(), e.getValue()))
                .sorted(Comparator.comparingLong(GroupMetric.Item::value).reversed()
                        .thenComparing(GroupMetric.Item::label))
                .limit(10)
                .toList();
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
            List<GroupMetric.Item> recentFollowers,
            List<GroupMetric.Item> topTagsByLikes,
            List<GroupMetric.Item> memberInterests
    ) {}
}
