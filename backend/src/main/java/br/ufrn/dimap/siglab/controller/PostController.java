package br.ufrn.dimap.siglab.controller;

import br.ufrn.dimap.siglab.dto.CreatePostRequestDTO;
import br.ufrn.dimap.siglab.dto.PostLikeDTO;
import br.ufrn.dimap.siglab.dto.UpdatePostRequestDTO;
import br.ufrn.dimap.siglab.model.Post;
import br.ufrn.dimap.siglab.model.User;
import br.ufrn.dimap.siglab.service.PostService;
import br.ufrn.dimap.siglab.service.SessionUser;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/research-groups/{groupId}/posts")
public class PostController {
    private final PostService posts;
    private final SessionUser sessionUser;

    public PostController(PostService posts, SessionUser sessionUser) {
        this.posts = posts; this.sessionUser = sessionUser;
    }

    @GetMapping
    public List<Post> list(@PathVariable String groupId, HttpServletRequest request) {
        return posts.list(groupId, sessionUser.find(request).map(User::getEmail).orElse(null));
    }

    @GetMapping("/{postId}")
    public Post get(@PathVariable String groupId, @PathVariable Long postId, HttpServletRequest request) {
        return posts.get(groupId, postId, sessionUser.find(request).map(User::getEmail).orElse(null));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Post create(@PathVariable String groupId, @Valid @RequestBody CreatePostRequestDTO body, HttpServletRequest request) {
        return posts.create(groupId, sessionUser.require(request).getEmail(), body.getTitle(), body.getDescription(),
                body.getContent(), body.getKeywords(), body.getPostType(), body.getKeywords());
    }

    @PutMapping("/{postId}")
    public Post update(@PathVariable String groupId, @PathVariable Long postId,
                       @Valid @RequestBody UpdatePostRequestDTO body, HttpServletRequest request) {
        return posts.update(groupId, postId, sessionUser.require(request).getEmail(), body.getTitle(), body.getDescription(),
                body.getContent(), body.getKeywords(), body.getPostType(), body.getKeywords());
    }

    @DeleteMapping("/{postId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable String groupId, @PathVariable Long postId, HttpServletRequest request) {
        posts.delete(groupId, postId, sessionUser.require(request).getEmail());
    }

    @GetMapping("/{postId}/like")
    public PostLikeDTO likeStatus(@PathVariable String groupId, @PathVariable Long postId, HttpServletRequest request) {
        return posts.likeStatus(groupId, postId, sessionUser.require(request).getEmail());
    }

    @PostMapping("/{postId}/like")
    public PostLikeDTO like(@PathVariable String groupId, @PathVariable Long postId, HttpServletRequest request) {
        return posts.like(groupId, postId, sessionUser.require(request).getEmail());
    }

    @DeleteMapping("/{postId}/like")
    public PostLikeDTO unlike(@PathVariable String groupId, @PathVariable Long postId, HttpServletRequest request) {
        return posts.unlike(groupId, postId, sessionUser.require(request).getEmail());
    }
}
