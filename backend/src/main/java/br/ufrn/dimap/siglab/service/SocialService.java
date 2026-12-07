package br.ufrn.dimap.siglab.service;

import br.ufrn.dimap.siglab.exception.AuthenticationRequiredException;
import br.ufrn.dimap.siglab.exception.InvalidInterestAreasException;
import br.ufrn.dimap.siglab.exception.ResourceNotFoundException;
import br.ufrn.dimap.siglab.framework.profile.UserProfileRegistry;
import br.ufrn.dimap.siglab.framework.recommendation.SocialRecommendation;
import br.ufrn.dimap.siglab.integration.EmbeddingProvider;
import br.ufrn.dimap.siglab.model.Post;
import br.ufrn.dimap.siglab.model.ResearchGroup;
import br.ufrn.dimap.siglab.model.User;
import br.ufrn.dimap.siglab.repository.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

@Service
public class SocialService {
    private final UserRepository users;
    private final ResearchGroupRepository groups;
    private final PostRepository posts;
    private final VectorRepository vectors;
    private final FollowRepository follows;
    private final PostLikeRepository likes;
    private final EmbeddingProvider embeddings;
    private final UserProfileRegistry profiles;
    private final SocialRecommendation recommendation;
    private final InterestService interests;

    public SocialService(UserRepository users, ResearchGroupRepository groups, PostRepository posts,
                         VectorRepository vectors, FollowRepository follows, PostLikeRepository likes, EmbeddingProvider embeddings,
                         UserProfileRegistry profiles, SocialRecommendation recommendation, InterestService interests,
                         @Value("${RECOMMENDATION_MAX_DISTANCE:0.65}") double maxFollowedDistance) {
        this.users = users; this.groups = groups; this.posts = posts; this.vectors = vectors; this.follows = follows; this.likes = likes; this.embeddings = embeddings;
        this.profiles = profiles; this.recommendation = recommendation; this.interests = interests;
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
        follows.user(me, target, topics, topics == null ? null : embeddings.embed(String.join(", ", topics)));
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
    }

    @Transactional
    public void unfollowUser(Long me, Long target) { follows.unfollowUser(me, target); }

    @Transactional
    public void unfollowGroup(Long me, String target) { follows.unfollowGroup(me, target); }

    public List<User> suggestedUsers(Long userId) {
        return recommendation.people(userId).stream()
                .map(users::findById).flatMap(Optional::stream).toList();
    }

    public List<ResearchGroup> suggestedGroups(Long userId) {
        return recommendation.groups(userId).stream()
                .map(groups::findById).flatMap(Optional::stream).toList();
    }

    public List<Post> feed(Long userId, boolean followedOnly) {
        return recommendation.posts(userId, followedOnly).stream()
                .map(posts::findById).flatMap(Optional::stream).toList();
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
        likes.refreshVector(me);
        return new PostLike(true, likes.count(postId));
    }

    @Transactional
    public PostLike unlikePost(Long me, Long postId) {
        if (!posts.existsById(postId)) throw new ResourceNotFoundException("Post não encontrado.");
        likes.unlike(me, postId);
        likes.refreshVector(me);
        return new PostLike(false, likes.count(postId));
    }
}
