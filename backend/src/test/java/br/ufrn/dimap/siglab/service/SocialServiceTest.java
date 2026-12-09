package br.ufrn.dimap.siglab.service;

import br.ufrn.dimap.siglab.fan.FanProfileDefinition;
import br.ufrn.dimap.siglab.framework.profile.UserProfileRegistry;
import br.ufrn.dimap.siglab.framework.recommendation.SocialRecommendation;
import br.ufrn.dimap.siglab.integration.EmbeddingProvider;
import br.ufrn.dimap.siglab.model.User;
import br.ufrn.dimap.siglab.repository.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class SocialServiceTest {
    @Mock UserRepository users;
    @Mock FanGroupRepository groups;
    @Mock PostRepository posts;
    @Mock FollowRepository follows;
    @Mock PostLikeRepository likes;
    @Mock EmbeddingProvider embeddings;
    @Mock UserProfileRegistry profiles;
    @Mock SocialRecommendation recommendation;
    @Mock FanProfileDefinition fanProfile;

    @Test void refusesSelfFollowWithoutWriting() {
        SocialService service = service();
        assertThrows(IllegalArgumentException.class, () -> service.followUser(1L, 1L, null));
        verify(follows, never()).user(any(), any(), any(), any(), any());
    }

    @Test void rejectsUnknownGroupBeforePersisting() {
        when(groups.existsById("g-404")).thenReturn(false);
        SocialService service = service();
        assertThrows(br.ufrn.dimap.siglab.exception.ResourceNotFoundException.class, () -> service.followGroup(1L, "g-404"));
        verify(follows, never()).group(any(), any());
    }

    private SocialService service() {
        return new SocialService(users, groups, posts, follows, likes, embeddings, profiles, recommendation, fanProfile);
    }
}
