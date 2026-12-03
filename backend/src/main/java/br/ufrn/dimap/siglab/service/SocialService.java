package br.ufrn.dimap.siglab.service;

import br.ufrn.dimap.siglab.exception.ResourceNotFoundException;
import br.ufrn.dimap.siglab.exception.AuthenticationRequiredException;
import br.ufrn.dimap.siglab.model.Post;
import br.ufrn.dimap.siglab.model.ResearchGroup;
import br.ufrn.dimap.siglab.model.User;
import br.ufrn.dimap.siglab.repository.*;
import br.ufrn.dimap.siglab.recommendation.SocialRecommendation;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.List;
import java.util.Optional;

@Service
public class SocialService {
    private final UserRepository users;
    private final ResearchGroupRepository groups;
    private final PostRepository posts;
    private final FollowRepository follows;
    private final PostLikeRepository likes;
    private final SocialRecommendation recommendation;

    public SocialService(UserRepository users, ResearchGroupRepository groups, PostRepository posts,
                         FollowRepository follows, PostLikeRepository likes, SocialRecommendation recommendation) {
        this.users = users;
        this.groups = groups;
        this.posts = posts;
        this.follows = follows;
        this.likes = likes;
        this.recommendation = recommendation;
    }

    public Long userId(Object value) {
        if (!(value instanceof Long id) || !users.existsById(id)) throw new AuthenticationRequiredException("Entre para continuar.");
        return id;
    }
    @Transactional
    public void followResearcher(Long me, Long target) {
        if (me.equals(target)) {
            throw new IllegalArgumentException("Não é possível seguir a si mesmo.");
        }
        if (!users.existsById(target)) {
            throw new ResourceNotFoundException("Pesquisador não encontrado.");
        }
        follows.researcher(me, target);
    }

    @Transactional
    public void followGroup(Long me, String target) {
        if (!groups.existsById(target)) throw new ResourceNotFoundException("Grupo não encontrado.");
        follows.group(me, target);
    }
    @Transactional
    public void unfollowResearcher(Long me, Long target) { follows.unfollowResearcher(me, target); }
    @Transactional
    public void unfollowGroup(Long me, String target) { follows.unfollowGroup(me, target); }
    public List<User> researchers(Long userId) {
        return recommendation.people(userId).stream()
                .map(users::findById).flatMap(Optional::stream).toList();
    }

    public List<ResearchGroup> groups(Long userId) {
        return recommendation.groups(userId).stream()
                .map(groups::findById).flatMap(Optional::stream).toList();
    }

    public List<Post> feed(Long userId, boolean followedOnly) {
        return recommendation.posts(userId, followedOnly).stream()
                .map(posts::findById).flatMap(Optional::stream).toList();
    }

    @Transactional(readOnly = true)
    public List<Post> recentPosts() { return posts.findTop6ByOrderByCreatedAtDesc(); }
    public List<Long> followedResearchers(Long me) { return follows.researchers(me); }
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
        return new PostLike(true, likes.count(postId));
    }
    @Transactional
    public PostLike unlikePost(Long me, Long postId) {
        if (!posts.existsById(postId)) throw new ResourceNotFoundException("Post não encontrado.");
        likes.unlike(me, postId);
        return new PostLike(false, likes.count(postId));
    }
}
