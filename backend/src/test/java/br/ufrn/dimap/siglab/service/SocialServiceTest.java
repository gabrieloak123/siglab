package br.ufrn.dimap.siglab.service;

import org.springframework.context.ApplicationEventPublisher;
import br.ufrn.dimap.siglab.framework.recommendation.RecommendationChange;
import br.ufrn.dimap.siglab.framework.recommendation.FeedPage;
import br.ufrn.dimap.siglab.repository.*;
import br.ufrn.dimap.siglab.framework.profile.UserProfileRegistry;
import br.ufrn.dimap.siglab.framework.recommendation.SocialRecommendation;
import br.ufrn.dimap.siglab.service.InterestService;
import br.ufrn.dimap.siglab.model.User;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class SocialServiceTest {
    @Mock UserRepository users;
    @Mock ResearchGroupRepository groups;
    @Mock PostRepository posts;
    @Mock FollowRepository follows;
    @Mock PostLikeRepository likes;
    @Mock UserProfileRegistry profiles;
    @Mock SocialRecommendation recommendation;
    @Mock InterestService interests;
    @Mock ApplicationEventPublisher events;
    @Test void refusesSelfFollowWithoutWriting() {
        SocialService service = service();
        assertThrows(IllegalArgumentException.class, () -> service.followUser(1L,1L,null));
        verifyNoInteractions(follows);
    }
    @Test void requiresExistingTarget() {
        SocialService service = service();
        when(users.findById(2L)).thenReturn(java.util.Optional.empty());
        assertThrows(br.ufrn.dimap.siglab.exception.ResourceNotFoundException.class, () -> service.followUser(1L,2L,null));
        verifyNoInteractions(follows);
    }
    @Test void followsExistingTarget() {
        SocialService service = service();
        when(users.findById(2L)).thenReturn(java.util.Optional.of(User.builder().id(2L).email("a@b.com").name("A").build()));
        service.followUser(1L,2L,null);
        verify(follows).user(1L,2L,null);
    }
    @Test void likesExistingPostIdempotently() {
        SocialService service = service();
        when(posts.existsById(7L)).thenReturn(true);
        when(likes.count(7L)).thenReturn(3L);
        assertEquals(new SocialService.PostLike(true, 3), service.likePost(1L, 7L));
        verify(likes).like(1L, 7L);
        verify(events).publishEvent(new RecommendationChange(RecommendationChange.Kind.POST_LIKE_CHANGED, "7", 1L));
    }

    @Test void unlikeExistingPostPublishesChange() {
        SocialService service = service();
        when(posts.existsById(7L)).thenReturn(true);
        when(likes.count(7L)).thenReturn(2L);
        assertEquals(new SocialService.PostLike(false, 2), service.unlikePost(1L, 7L));
        verify(likes).unlike(1L, 7L);
        verify(events).publishEvent(new RecommendationChange(RecommendationChange.Kind.POST_LIKE_CHANGED, "7", 1L));
    }

    @Test void usesCachedRecommendations() {
        SocialService service = service();
        when(recommendation.people(1L)).thenReturn(java.util.List.of(2L));
        when(recommendation.groups(1L)).thenReturn(java.util.List.of("g1"));
        when(recommendation.posts(1L, true, null, 20)).thenReturn(new FeedPage<>(java.util.List.of(), null));
        when(users.findById(2L)).thenReturn(java.util.Optional.of(User.builder().id(2L).email("a@b.com").name("A").build()));
        when(groups.findById("g1")).thenReturn(java.util.Optional.of(br.ufrn.dimap.siglab.model.ResearchGroup.builder().group_id("g1").name("G").build()));

        service.suggestedUsers(1L); service.suggestedUsers(1L);
        service.suggestedGroups(1L);
        service.feed(1L, true, null);

        verify(recommendation, times(2)).people(1L);
        verify(recommendation).groups(1L);
        verify(recommendation).posts(1L, true, null, 20);
        verifyNoInteractions(follows);
    }

    @Test void feedOrdersByCachedRanking() {
        SocialService service = service();
        var p1 = br.ufrn.dimap.siglab.model.Post.builder().id(1L).groupId("g").title("first").build();
        var p2 = br.ufrn.dimap.siglab.model.Post.builder().id(2L).groupId("g").title("second").build();
        when(recommendation.posts(1L, false, null, 20)).thenReturn(new FeedPage<>(java.util.List.of(1L, 2L), null));
        when(posts.findAllById(java.util.List.of(1L, 2L))).thenReturn(java.util.List.of(p2, p1));
        assertEquals(java.util.List.of("first", "second"), service.feed(1L, false, null).items().stream().map(br.ufrn.dimap.siglab.model.Post::getTitle).toList());
    }

    @Test void discoversThreeInterestAreasFromSelectedPosts() {
        SocialService service = service();
        var post = br.ufrn.dimap.siglab.model.Post.builder().id(1L).title("IA").tags(new String[]{"IA", "Robótica"}).keywords(new String[]{"IA", "Visão"}).build();
        when(posts.findAllById(java.util.List.of(1L))).thenReturn(java.util.List.of(post));
        when(interests.discoverFromPosts(java.util.List.of(post))).thenReturn(new String[]{"IA", "Robótica", "Visão"});
        assertArrayEquals(new String[]{"IA", "Robótica", "Visão"}, service.discoverInterestAreas(java.util.List.of(1L)));
    }

    private SocialService service() { return new SocialService(users, groups, posts, follows, likes, profiles, recommendation, interests, events); }
}
