package br.ufrn.dimap.siglab.service;

import br.ufrn.dimap.siglab.exception.ResourceNotFoundException;
import br.ufrn.dimap.siglab.model.Post;
import br.ufrn.dimap.siglab.framework.recommendation.RecommendationChange;
import br.ufrn.dimap.siglab.model.User;
import br.ufrn.dimap.siglab.repository.*;
import br.ufrn.dimap.siglab.research.ResearchProfileDefinition;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PostServiceTest {
    @Mock PostRepository posts;
    @Mock ResearchGroupRepository groups;
    @Mock UserRepository users;
    @Mock IndexingQueue indexing;
    @Mock PostLikeRepository likes;
    @Mock ApplicationEventPublisher events;
    @Mock InterestService interests;
    @Mock ResearchProfileDefinition research;
    PostService service;

    @BeforeEach void setup() {
        service = new PostService(posts, groups, users, indexing, likes, events, interests, research);
    }

    private void leader() {
        when(groups.existsById("lab")).thenReturn(true);
        when(users.existsByEmail("leader@lab.org")).thenReturn(true);
        when(users.findByEmail("leader@lab.org")).thenReturn(Optional.of(User.builder().id(4L).email("leader@lab.org").name("L").build()));
        when(research.hasRole(4L, "lab", ResearchProfileDefinition.ROLE_LEADER)).thenReturn(true);
    }

    @Test void articleRequiresKeywordsBeforePersistence() {
        leader();
        assertThrows(IllegalArgumentException.class,
                () -> service.create("lab", "leader@lab.org", "t", "s", "Corpo", new String[0], "ARTIGO", new String[0]));
        verifyNoInteractions(posts, indexing);
    }

    @Test void otherPostQueuesKeywordGenerationAndIndexing() {
        leader();
        when(posts.save(any(Post.class))).thenAnswer(invocation -> { Post post = invocation.getArgument(0); post.setId(9L); return post; });
        Post saved = service.create("lab", "leader@lab.org", "Título", "s", "Corpo", new String[0], "OUTROS", new String[0]);
        assertEquals(0, saved.getTags().length);
        verify(indexing).enqueue("POST", "9");
    }

    @Test void publishingAnnouncesTheFollowers() {
        leader();
        when(posts.save(any(Post.class))).thenAnswer(invocation -> { Post post = invocation.getArgument(0); post.setId(9L); return post; });
        service.create("lab", "leader@lab.org", "Título", "s", "Corpo", new String[0], "OUTROS", new String[0]);
        ArgumentCaptor<PostPublishedEvent> event = ArgumentCaptor.forClass(PostPublishedEvent.class);
        verify(events).publishEvent(event.capture());
        PostPublishedEvent published = event.getValue();
        verify(events).publishEvent(new RecommendationChange(RecommendationChange.Kind.POST_CREATED, "9", published.publisherUserId()));
        assertEquals("lab", published.groupId());
        assertEquals(9L, published.postId());
    }

    @Test void anonymousVisitorCanListGroupPosts() {
        when(groups.existsById("lab")).thenReturn(true);
        when(posts.findByGroupIdOrderByCreatedAtDesc("lab")).thenReturn(List.of(Post.builder().id(1L).groupId("lab").build()));
        assertEquals(1, service.list("lab", null).size());
        verify(posts).findByGroupIdOrderByCreatedAtDesc("lab");
    }

    @Test void knownUserCanReadASingleGroupPost() {
        when(groups.existsById("lab")).thenReturn(true);
        when(posts.findByIdAndGroupId(3L, "lab")).thenReturn(Optional.of(Post.builder().id(3L).groupId("lab").title("Post").build()));
        assertEquals(3L, service.get("lab", 3L, "u@lab.org").getId());
    }

    @Test void unknownEmailCanStillReadPublicGroupPosts() {
        when(groups.existsById("lab")).thenReturn(true);
        when(posts.findByGroupIdOrderByCreatedAtDesc("lab")).thenReturn(List.of());
        assertDoesNotThrow(() -> service.list("lab", "desconhecido@lab.org"));
        verify(posts).findByGroupIdOrderByCreatedAtDesc("lab");
    }

    @Test void missingGroupIsReported() {
        when(groups.existsById("lab")).thenReturn(false);
        assertThrows(ResourceNotFoundException.class, () -> service.list("lab", "u@lab.org"));
        verifyNoInteractions(posts);
    }
}
