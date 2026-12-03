package br.ufrn.dimap.siglab.service;

import br.ufrn.dimap.siglab.repository.*;
import br.ufrn.dimap.siglab.recommendation.SocialRecommendation;
import br.ufrn.dimap.siglab.exception.ResourceNotFoundException;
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
    @Mock SocialRecommendation recommendation;
    @Mock FollowRepository follows;
    @Mock PostLikeRepository likes;
    @Test void refusesSelfFollowWithoutWriting() {
        SocialService service = service();
        assertThrows(IllegalArgumentException.class, () -> service.followResearcher(1L, 1L));
        verifyNoInteractions(follows);
    }
    @Test void followingExistingResearcherIsIdempotentInRepository() {
        SocialService service = service();
        when(users.existsById(2L)).thenReturn(true);
        service.followResearcher(1L, 2L);
        verify(follows).researcher(1L, 2L);
    }
    @Test void refusesToFollowAnUnknownResearcher() {
        SocialService service = service();
        assertThrows(ResourceNotFoundException.class, () -> service.followResearcher(1L, 2L));
        verifyNoInteractions(follows);
    }
    @Test void followedFeedDelegatesToTheConfiguredStrategy() {
        SocialService service = service();
        when(recommendation.posts(1L, true)).thenReturn(java.util.List.of());
        assertTrue(service.feed(1L, true).isEmpty());
        verify(recommendation).posts(1L, true);
    }
    @Test void recentPostsDoNotRequireRecommendationBackfill() {
        SocialService service = service();
        when(posts.findTop6ByOrderByCreatedAtDesc()).thenReturn(java.util.List.of());
        assertTrue(service.recentPosts().isEmpty());
        verifyNoInteractions(recommendation);
    }
    @Test void likesExistingPostIdempotently() {
        SocialService service = service();
        when(posts.existsById(7L)).thenReturn(true);
        when(likes.count(7L)).thenReturn(3L);
        assertEquals(new SocialService.PostLike(true, 3), service.likePost(1L, 7L));
        verify(likes).like(1L, 7L);
    }
    private SocialService service() { return new SocialService(users, groups, posts, follows, likes, recommendation); }
}
