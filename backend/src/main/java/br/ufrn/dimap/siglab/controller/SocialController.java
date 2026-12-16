package br.ufrn.dimap.siglab.controller;

import br.ufrn.dimap.siglab.dto.DiscoveryRequest;
import br.ufrn.dimap.siglab.dto.DiscoveryResponse;
import br.ufrn.dimap.siglab.framework.recommendation.FeedPage;
import br.ufrn.dimap.siglab.model.FanGroup;
import br.ufrn.dimap.siglab.model.Post;
import br.ufrn.dimap.siglab.model.User;
import br.ufrn.dimap.siglab.service.SocialService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/social")
public class SocialController {
    private final SocialService social;
    public SocialController(SocialService social) {
        this.social = social;
    }
    private Long me(HttpServletRequest request) {
        var session = request.getSession(false);
        return social.userId(session == null ? null : session.getAttribute("userId"));
    }

    @GetMapping("/suggestions/researchers")
    public List<User> suggestedUsers(HttpServletRequest req) { return social.suggestedUsers(me(req)); }

    @GetMapping("/suggestions/groups")
    public List<FanGroup> suggestedGroups(HttpServletRequest req) { return social.suggestedGroups(me(req)); }

    @GetMapping("/feed")
    public FeedPage<Post> feed(HttpServletRequest req,
                               @RequestParam(defaultValue = "false") boolean followedOnly,
                               @RequestParam(required = false) String cursor) {
        return social.feed(me(req), followedOnly, cursor);
    }

    @GetMapping("/recent-posts")
    public List<Post> recentPosts() { return social.recentPosts(); }

    @PostMapping("/discover-interests")
    public DiscoveryResponse discoverInterests(@RequestBody(required = false) DiscoveryRequest request) {
        List<Long> ids = request == null || request.postIds() == null ? List.of() : request.postIds();
        return new DiscoveryResponse(social.discoverInterestAreas(ids));
    }

    @GetMapping("/following")
    public Map<String, Object> following(HttpServletRequest req) {
        Long id = me(req);
        return Map.of("researchers", social.followedUsers(id), "groups", social.followedGroups(id));
    }

    @GetMapping("/researchers/{id}/topics")
    public List<String> topics(@PathVariable Long id) { return social.followTopics(id); }

    public record FollowRequest(String[] topics) {}

    @PostMapping("/researchers/{id}/follow")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void followUser(HttpServletRequest req, @PathVariable Long id, @RequestBody(required = false) FollowRequest body) {
        social.followUser(me(req), id, body == null ? null : body.topics());
    }

    @DeleteMapping("/researchers/{id}/follow")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void unfollowUser(HttpServletRequest req, @PathVariable Long id) { social.unfollowUser(me(req), id); }

    @PostMapping("/groups/{id}/follow")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void followGroup(HttpServletRequest req, @PathVariable String id) { social.followGroup(me(req), id); }

    @DeleteMapping("/groups/{id}/follow")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void unfollowGroup(HttpServletRequest req, @PathVariable String id) { social.unfollowGroup(me(req), id); }

    @GetMapping("/posts/{id}/like")
    public SocialService.PostLike postLike(HttpServletRequest req, @PathVariable Long id) { return social.postLike(me(req), id); }

    @PostMapping("/posts/{id}/like")
    public SocialService.PostLike likePost(HttpServletRequest req, @PathVariable Long id) { return social.likePost(me(req), id); }

    @DeleteMapping("/posts/{id}/like")
    public SocialService.PostLike unlikePost(HttpServletRequest req, @PathVariable Long id) { return social.unlikePost(me(req), id); }
}
