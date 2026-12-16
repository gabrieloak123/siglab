package br.ufrn.dimap.siglab.service;

import br.ufrn.dimap.siglab.framework.recommendation.RecommendationChange;
import static br.ufrn.dimap.siglab.framework.recommendation.RecommendationChange.Kind.*;

import br.ufrn.dimap.siglab.exception.AuthenticationRequiredException;
import br.ufrn.dimap.siglab.exception.InvalidInterestAreasException;
import br.ufrn.dimap.siglab.exception.ResourceNotFoundException;
import br.ufrn.dimap.siglab.fan.FanProfileDefinition;
import br.ufrn.dimap.siglab.framework.profile.UserProfileRegistry;
import br.ufrn.dimap.siglab.framework.recommendation.FeedPage;
import br.ufrn.dimap.siglab.framework.recommendation.SocialRecommendation;
import org.springframework.context.ApplicationEventPublisher;
import br.ufrn.dimap.siglab.model.FanGroup;
import br.ufrn.dimap.siglab.model.Post;
import br.ufrn.dimap.siglab.model.User;
import br.ufrn.dimap.siglab.repository.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

@Service
public class SocialService {
    private final UserRepository users;
    private final FanGroupRepository groups;
    private final PostRepository posts;
    private final FollowRepository follows;
    private final PostLikeRepository likes;
    private final ApplicationEventPublisher events;
    private final UserProfileRegistry profiles;
    private final SocialRecommendation recommendation;
    private final FanProfileDefinition fanProfile;

    public SocialService(UserRepository users, FanGroupRepository groups, PostRepository posts,
                         FollowRepository follows, PostLikeRepository likes, ApplicationEventPublisher events,
                         UserProfileRegistry profiles, SocialRecommendation recommendation,
                         FanProfileDefinition fanProfile) {
        this.users = users;
        this.groups = groups;
        this.posts = posts;
        this.follows = follows;
        this.likes = likes;
        this.events = events;
        this.profiles = profiles;
        this.recommendation = recommendation;
        this.fanProfile = fanProfile;
    }

    public Long userId(Object value) {
        if (!(value instanceof Long id) || !users.existsById(id)) throw new AuthenticationRequiredException("Entre para continuar.");
        return id;
    }

    @Transactional
    public void followUser(Long me, Long target, String[] requestedTopics) {
        if (me.equals(target)) throw new IllegalArgumentException("Não é possível seguir a si mesmo.");
        User targetUser = users.findById(target).orElseThrow(() -> new ResourceNotFoundException("Usuário não encontrado."));
        List<String> availableTopics = profiles.all().stream()
                .flatMap(def -> def.publicTopics(targetUser.getId()).stream())
                .distinct().toList();
        String[] topics = validateFollowTopics(requestedTopics, availableTopics);

        Set<String> teamSet = toSet((String[]) fanProfile.read(targetUser.getId()).map(p -> p.attributes().get("followed_teams")).orElse(new String[0]));
        String favorite = (String) fanProfile.read(targetUser.getId()).map(p -> p.attributes().get("favorite_team")).orElse(null);
        if (favorite != null && !favorite.isBlank()) teamSet.add(favorite.trim().toLowerCase(Locale.ROOT));
        Set<String> leagueSet = toSet((String[]) fanProfile.read(targetUser.getId()).map(p -> p.attributes().get("followed_leagues")).orElse(new String[0]));

        String[] followedTeams = topics == null ? null : Arrays.stream(topics).filter(t -> teamSet.contains(t.toLowerCase(Locale.ROOT))).toArray(String[]::new);
        String[] followedLeagues = topics == null ? null : Arrays.stream(topics).filter(t -> leagueSet.contains(t.toLowerCase(Locale.ROOT))).toArray(String[]::new);
        if (followedTeams != null && followedTeams.length == 0) followedTeams = null;
        if (followedLeagues != null && followedLeagues.length == 0) followedLeagues = null;

        follows.user(me, target, followedTeams, followedLeagues);
        events.publishEvent(new RecommendationChange(USER_FOLLOW_CHANGED, target.toString(), me));
    }

    @Transactional
    public void followUser(Long me, Long target) {
        followUser(me, target, null);
    }

    private String[] validateFollowTopics(String[] requested, List<String> available) {
        if (requested == null || requested.length == 0) return null;
        var valid = available.stream()
                .collect(java.util.stream.Collectors.toMap(a -> a.trim().toLowerCase(Locale.ROOT), String::trim, (a, b) -> a));
        var selected = Arrays.stream(requested).filter(Objects::nonNull).map(String::trim).filter(a -> !a.isBlank())
                .map(a -> valid.get(a.toLowerCase(Locale.ROOT))).filter(Objects::nonNull).distinct().toArray(String[]::new);
        if (selected.length == 0 || selected.length != Arrays.stream(requested).filter(Objects::nonNull).map(String::trim).filter(a -> !a.isBlank()).distinct().count())
            throw new InvalidInterestAreasException("Selecione somente tópicos disponíveis no perfil do usuário.");
        return selected;
    }

    private Set<String> toSet(String[] values) {
        Set<String> out = new HashSet<>();
        if (values == null) return out;
        for (String v : values) if (v != null && !v.isBlank()) out.add(v.trim().toLowerCase(Locale.ROOT));
        return out;
    }

    @Transactional
    public void followGroup(Long me, String target) {
        if (!groups.existsById(target)) throw new ResourceNotFoundException("Grupo não encontrado.");
        follows.group(me, target);
        events.publishEvent(new RecommendationChange(GROUP_FOLLOW_CHANGED, target, me));
    }

    @Transactional
    public void unfollowUser(Long me, Long target) {
        follows.unfollowUser(me, target);
        events.publishEvent(new RecommendationChange(USER_FOLLOW_CHANGED, target.toString(), me));
    }

    @Transactional
    public void unfollowGroup(Long me, String target) {
        follows.unfollowGroup(me, target);
        events.publishEvent(new RecommendationChange(GROUP_FOLLOW_CHANGED, target, me));
    }

    public List<String> followTopics(Long targetUserId) {
        users.findById(targetUserId).orElseThrow(() -> new ResourceNotFoundException("Usuário não encontrado."));
        return profiles.all().stream().flatMap(def -> def.publicTopics(targetUserId).stream()).distinct().toList();
    }

    public List<User> suggestedUsers(Long userId) {
        return recommendation.people(userId).stream().map(users::findById).flatMap(Optional::stream).toList();
    }

    public List<FanGroup> suggestedGroups(Long userId) {
        return recommendation.groups(userId).stream().map(groups::findById).flatMap(Optional::stream).toList();
    }

    @Transactional(readOnly = true)
    public FeedPage<Post> feed(Long userId, boolean followedOnly, String cursor) {
        var page = recommendation.posts(userId, followedOnly, cursor, 20);
        var byId = new HashMap<Long, Post>();
        posts.findAllById(page.items()).forEach(post -> byId.put(post.getId(), post));
        return new FeedPage<>(
                page.items().stream().map(byId::get).filter(Objects::nonNull).toList(),
                page.nextCursor());
    }

    @Transactional(readOnly = true)
    public List<Post> recentPosts() { return posts.findTop6ByOrderByCreatedAtDesc(); }

    @Transactional(readOnly = true)
    public String[] discoverInterestAreas(List<Long> postIds) {
        // Compatibilidade: deriva tópicos a partir de tags/keywords dos posts curtidos.
        List<Long> ids = postIds == null ? List.of() : postIds.stream().filter(Objects::nonNull).distinct().limit(20).toList();
        if (ids.isEmpty()) return new String[0];
        LinkedHashSet<String> out = new LinkedHashSet<>();
        for (Post post : posts.findAllById(ids)) {
            if (post.getKeywords() != null) for (String k : post.getKeywords()) add(out, k);
            if (post.getTags() != null) for (String t : post.getTags()) add(out, t);
            if (out.size() >= 3) break;
        }
        return out.stream().limit(3).toArray(String[]::new);
    }
    private void add(Set<String> out, String v) { if (v != null && !v.isBlank()) out.add(v.trim()); }

    public List<Long> followedUsers(Long me) { return follows.users(me); }
    public List<String> followedGroups(Long me) { return follows.groups(me); }

    public record PostLike(boolean liked, long count) {}

    @Transactional(readOnly = true)
    public PostLike postLike(Long me, Long postId) {
        if (!posts.existsById(postId)) throw new ResourceNotFoundException("Post não encontrado.");
        return new PostLike(likes.liked(me, postId), likes.count(postId));
    }

    @Transactional
    public PostLike likePost(Long me, Long postId) {
        if (!posts.existsById(postId)) throw new ResourceNotFoundException("Post não encontrado.");
        likes.like(me, postId);
        events.publishEvent(new RecommendationChange(POST_LIKE_CHANGED, postId.toString(), me));
        return new PostLike(true, likes.count(postId));
    }

    @Transactional
    public PostLike unlikePost(Long me, Long postId) {
        if (!posts.existsById(postId)) throw new ResourceNotFoundException("Post não encontrado.");
        likes.unlike(me, postId);
        events.publishEvent(new RecommendationChange(POST_LIKE_CHANGED, postId.toString(), me));
        return new PostLike(false, likes.count(postId));
    }
}
