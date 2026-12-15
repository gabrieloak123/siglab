package br.ufrn.dimap.siglab.service;

import br.ufrn.dimap.siglab.framework.recommendation.RecommendationChange;
import static br.ufrn.dimap.siglab.framework.recommendation.RecommendationChange.Kind.*;
import org.springframework.context.ApplicationEventPublisher;
import br.ufrn.dimap.siglab.framework.recommendation.FeedPage;
import br.ufrn.dimap.siglab.exception.AuthenticationRequiredException;
import br.ufrn.dimap.siglab.exception.InvalidInterestAreasException;
import br.ufrn.dimap.siglab.exception.ResourceNotFoundException;
import br.ufrn.dimap.siglab.framework.profile.UserProfileRegistry;
import br.ufrn.dimap.siglab.framework.recommendation.SocialRecommendation;
import br.ufrn.dimap.siglab.model.Post;
import br.ufrn.dimap.siglab.model.ResearchGroup;
import br.ufrn.dimap.siglab.model.User;
import br.ufrn.dimap.siglab.repository.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

@Service
public class SocialService {
    private final UserRepository users;
    private final ResearchGroupRepository groups;
    private final PostRepository posts;
    private final FollowRepository follows;
    private final PostLikeRepository likes;
    private final UserProfileRegistry profiles;
    private final SocialRecommendation recommendation;
    private static final int FEED_PAGE_SIZE = 20;
    private final InterestService interests;
    private final ApplicationEventPublisher events;

    public SocialService(UserRepository users, ResearchGroupRepository groups, PostRepository posts,
                         FollowRepository follows, PostLikeRepository likes, UserProfileRegistry profiles,
                         SocialRecommendation recommendation, InterestService interests,
                         ApplicationEventPublisher events) {
        this.users = users;
        this.groups = groups;
        this.posts = posts;
        this.follows = follows;
        this.likes = likes;
        this.profiles = profiles;
        this.recommendation = recommendation;
        this.interests = interests;
        this.events = events;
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
        follows.user(me, target, topics);
        events.publishEvent(new RecommendationChange(USER_FOLLOW_CHANGED, target.toString(), me));
    }

    @Transactional
    public void followUser(Long me, Long target) {
        followUser(me, target, null);
    }

    private String[] validateFollowTopics(String[] requested, List<String> available) {
        if (requested == null || requested.length == 0) return null;
        var valid = available.stream()
                .collect(java.util.stream.Collectors.toMap(a -> a.trim().toLowerCase(java.util.Locale.ROOT), String::trim, (a, b) -> a));
        var selected = java.util.Arrays.stream(requested).filter(java.util.Objects::nonNull).map(String::trim).filter(a -> !a.isBlank())
                .map(a -> valid.get(a.toLowerCase(java.util.Locale.ROOT))).filter(java.util.Objects::nonNull).distinct().toArray(String[]::new);
        if (selected.length == 0 || selected.length != java.util.Arrays.stream(requested).filter(java.util.Objects::nonNull).map(String::trim).filter(a -> !a.isBlank()).distinct().count())
            throw new InvalidInterestAreasException("Selecione somente tópicos disponíveis no perfil do usuário.");
        return selected;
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

    public List<User> suggestedUsers(Long userId) {
        return recommendation.people(userId).stream()
                .map(users::findById).flatMap(Optional::stream).toList();
    }

    public List<ResearchGroup> suggestedGroups(Long userId) {
        return recommendation.groups(userId).stream()
                .map(groups::findById).flatMap(Optional::stream).toList();
    }

    @Transactional(readOnly = true)
    public FeedPage<Post> feed(Long userId, boolean followedOnly, String cursor) {
        var page = recommendation.posts(userId, followedOnly, cursor, FEED_PAGE_SIZE);
        var byId = new HashMap<Long, Post>();
        posts.findAllById(page.items()).forEach(post -> byId.put(post.getId(), post));
        List<Post> ordered = page.items().stream().map(byId::get).filter(Objects::nonNull).toList();
        return new FeedPage<>(ordered, page.nextCursor());
    }

    @Transactional(readOnly = true)
    public List<Post> recentPosts() { return posts.findTop6ByOrderByCreatedAtDesc(); }

    @Transactional(readOnly = true)
    public String[] discoverInterestAreas(List<Long> postIds) {
        List<Long> ids = postIds == null ? List.of()
                : postIds.stream().filter(Objects::nonNull).distinct().limit(20).toList();
        List<Post> selected = ids.isEmpty() ? List.of() : posts.findAllById(ids);
        return interests.discoverFromPosts(selected);
    }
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
