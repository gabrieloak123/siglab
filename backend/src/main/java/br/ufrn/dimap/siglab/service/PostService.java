package br.ufrn.dimap.siglab.service;

import br.ufrn.dimap.siglab.framework.recommendation.RecommendationChange;
import static br.ufrn.dimap.siglab.framework.recommendation.RecommendationChange.Kind.*;

import br.ufrn.dimap.siglab.dto.PostLikeDTO;
import br.ufrn.dimap.siglab.exception.AccessDeniedException;
import br.ufrn.dimap.siglab.exception.ResourceNotFoundException;
import br.ufrn.dimap.siglab.fan.FanProfileDefinition;
import br.ufrn.dimap.siglab.model.Post;
import br.ufrn.dimap.siglab.model.User;
import br.ufrn.dimap.siglab.repository.*;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

@Service
public class PostService {
    private final PostRepository posts;
    private final FanGroupRepository groups;
    private final UserRepository users;
    private final PostLikeRepository likes;
    private final ApplicationEventPublisher events;
    private final FanProfileDefinition fanProfile;

    public PostService(PostRepository posts, FanGroupRepository groups, UserRepository users,
                       PostLikeRepository likes,
                       ApplicationEventPublisher events, FanProfileDefinition fanProfile) {
        this.posts = posts; this.groups = groups; this.users = users;
        this.likes = likes; this.events = events;
        this.fanProfile = fanProfile;
    }

    @Transactional(readOnly = true)
    public List<Post> list(String groupId, String readerEmail) {
        checkGroup(groupId);
        return posts.findByGroupIdOrderByCreatedAtDesc(groupId);
    }

    @Transactional(readOnly = true)
    public Post get(String groupId, Long id, String readerEmail) {
        checkGroup(groupId);
        return post(groupId, id);
    }

    @Transactional
    public Post create(String groupId, String email, String title, String summary, String content, String[] tags, String postType, String[] keywords) {
        User leader = checkLeader(groupId, email);
        String[] cleanKeywords = terms(postType, keywords); // valida keywords (ARTIGO exige; OUTROS => [])
        String[] cleanTags = cleanTags(tags);
        Post post = posts.save(Post.builder().title(title).description(summary).content(content)
                .tags(cleanTags).keywords(cleanKeywords)
                .groupId(groupId).publisherUserId(leader.getId()).postType(postType.toUpperCase(Locale.ROOT)).build());
        events.publishEvent(new RecommendationChange(POST_CREATED, post.getId().toString(), leader.getId()));
        events.publishEvent(new PostPublishedEvent(groupId, post.getId(), leader.getId(), post.getTitle(),
                post.getDescription(), post.getContent(), post.getTags(), post.getKeywords()));
        return post;
    }

    @Transactional
    public Post update(String groupId, Long id, String email, String title, String summary, String content, String[] tags, String postType, String[] keywords) {
        checkLeader(groupId, email); Post post = post(groupId, id);
        String[] cleanKeywords = terms(postType, keywords);
        post.setTitle(title); post.setDescription(summary); post.setContent(content);
        post.setTags(cleanTags(tags)); post.setKeywords(cleanKeywords); post.setPostType(postType.toUpperCase(Locale.ROOT));
        Post saved = posts.save(post);
        events.publishEvent(new RecommendationChange(POST_UPDATED, saved.getId().toString(), saved.getPublisherUserId()));
        return saved;
    }

    @Transactional
    public void delete(String groupId, Long id, String email) {
        checkLeader(groupId, email); Post post = post(groupId, id);
        posts.delete(post);
        events.publishEvent(new RecommendationChange(POST_DELETED, post.getId().toString(), post.getPublisherUserId()));
    }

    @Transactional
    public PostLikeDTO like(String groupId, Long postId, String email) {
        checkReader(email); post(groupId, postId);
        User user = users.findByEmail(email).orElseThrow();
        likes.like(user.getId(), postId);
        events.publishEvent(new RecommendationChange(POST_LIKE_CHANGED, postId.toString(), user.getId()));
        return new PostLikeDTO(likes.count(postId), true);
    }

    @Transactional
    public PostLikeDTO unlike(String groupId, Long postId, String email) {
        checkReader(email); post(groupId, postId);
        User user = users.findByEmail(email).orElseThrow();
        likes.unlike(user.getId(), postId);
        events.publishEvent(new RecommendationChange(POST_LIKE_CHANGED, postId.toString(), user.getId()));
        return new PostLikeDTO(likes.count(postId), false);
    }

    @Transactional(readOnly = true)
    public PostLikeDTO likeStatus(String groupId, Long postId, String email) {
        checkReader(email); post(groupId, postId);
        User user = users.findByEmail(email).orElseThrow();
        return new PostLikeDTO(likes.count(postId), likes.liked(user.getId(), postId));
    }

    private String[] terms(String type, String[] supplied) {
        if ("ARTIGO".equalsIgnoreCase(type)) {
            if (supplied == null || supplied.length == 0) throw new IllegalArgumentException("Artigo precisa de palavras-chave.");
            String[] clean = Arrays.stream(supplied).filter(s -> s != null && !s.isBlank()).map(String::trim)
                    .collect(java.util.stream.Collectors.toMap(s -> s.toLowerCase(Locale.ROOT), s -> s, (a, b) -> a, LinkedHashMap::new))
                    .values().toArray(String[]::new);
            if (clean.length == 0) throw new IllegalArgumentException("Artigo precisa de palavras-chave.");
            if (clean.length > 10 || Arrays.stream(clean).anyMatch(s -> s.length() > 100))
                throw new IllegalArgumentException("Informe no máximo 10 palavras-chave de até 100 caracteres.");
            return clean;
        }
        if ("OUTROS".equalsIgnoreCase(type)) return new String[0];
        throw new IllegalArgumentException("Tipo de post deve ser ARTIGO ou OUTROS.");
    }

    private String[] cleanTags(String[] supplied) {
        if (supplied == null) return new String[0];
        return Arrays.stream(supplied).filter(s -> s != null && !s.isBlank()).map(String::trim)
                .collect(java.util.stream.Collectors.toMap(s -> s.toLowerCase(Locale.ROOT), s -> s, (a, b) -> a, LinkedHashMap::new))
                .values().toArray(String[]::new);
    }

    private void checkGroup(String groupId) {
        if (!groups.existsById(groupId)) throw new ResourceNotFoundException("Grupo não encontrado: " + groupId);
    }

    private void checkReader(String email) {
        if (email == null || !users.existsByEmail(email)) throw new AccessDeniedException("Entre para acessar os posts.");
    }

    private User checkLeader(String groupId, String email) {
        checkGroup(groupId); checkReader(email);
        User user = users.findByEmail(email).orElseThrow();
        if (!fanProfile.hasRole(user.getId(), groupId, FanProfileDefinition.ROLE_LEADER))
            throw new AccessDeniedException("Apenas líderes podem gerenciar posts.");
        return user;
    }

    private Post post(String groupId, Long id) {
        return posts.findByIdAndGroupId(id, groupId).orElseThrow(() -> new ResourceNotFoundException("Post não encontrado no grupo."));
    }
}
