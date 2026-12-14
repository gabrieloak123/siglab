package br.ufrn.dimap.siglab.service;

import br.ufrn.dimap.siglab.controller.GroupDashboardController;
import br.ufrn.dimap.siglab.fan.FanMembershipRepository;
import br.ufrn.dimap.siglab.fan.FanProfileDefinition;
import br.ufrn.dimap.siglab.framework.profile.ProfileSnapshot;
import br.ufrn.dimap.siglab.model.Post;
import br.ufrn.dimap.siglab.model.User;
import br.ufrn.dimap.siglab.repository.FollowRepository;
import br.ufrn.dimap.siglab.repository.PostLikeRepository;
import br.ufrn.dimap.siglab.repository.PostRepository;
import br.ufrn.dimap.siglab.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class GroupDashboardApiTest {

    @Test
    void returnsGroupMetricsWithoutKanban() throws Exception {
        var users = mock(UserRepository.class);
        var memberships = mock(FanMembershipRepository.class);
        var fanProfile = mock(FanProfileDefinition.class);
        var posts = mock(PostRepository.class);
        var follows = mock(FollowRepository.class);
        var likes = mock(PostLikeRepository.class);
        var ana = User.builder().id(1L).name("Ana").build();
        var bia = User.builder().id(2L).name("Bia").build();
        when(users.findById(1L)).thenReturn(Optional.of(ana));
        when(fanProfile.isMember(1L, "lab")).thenReturn(true);
        when(memberships.findUsersByGroupId("lab")).thenReturn(List.of(ana, bia));
        when(fanProfile.read(1L)).thenReturn(Optional.of(new ProfileSnapshot(1L, Map.of("favorite_team", "Flamengo", "followed_teams", new String[0], "followed_leagues", new String[0]))));
        when(fanProfile.read(2L)).thenReturn(Optional.of(new ProfileSnapshot(2L, Map.of("favorite_team", "Vasco", "followed_teams", new String[0], "followed_leagues", new String[0]))));
        when(posts.findByGroupIdOrderByCreatedAtDesc("lab")).thenReturn(List.of(
                Post.builder().id(1L).groupId("lab").title("A").postType("ARTIGO").tags(new String[]{"Flamengo"}).build(),
                Post.builder().id(2L).groupId("lab").title("B").postType("OUTROS").tags(new String[]{"Flamengo", "Vasco"}).build()));
        when(follows.recentGroupFollowers("lab", 5)).thenReturn(List.of(new FollowRepository.GroupFollower(2L, "Bia", null)));
        when(likes.countsByGroup("lab")).thenReturn(Map.of(1L, 1L, 2L, 1L)); // post1=1 like, post2=1 like => flamengo soma 2

        var dashboard = new SiglabDashboardConfiguration().siglabDashboard(memberships, fanProfile, posts, follows, likes);
        var controller = new GroupDashboardController(new SessionUser(users), fanProfile, dashboard);
        var mvc = MockMvcBuilders.standaloneSetup(controller).build();

        mvc.perform(get("/api/fan-groups/lab/dashboard").sessionAttr("userId", 1L))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.metrics[0].id").value("members"))
                .andExpect(jsonPath("$.metrics[0].value").value(2))
                .andExpect(jsonPath("$.metrics[1].id").value("recent-followers"))
                .andExpect(jsonPath("$.metrics[1].items[0].label").value("Bia"))
                .andExpect(jsonPath("$.metrics[2].id").value("top-tags-by-likes"))
                .andExpect(jsonPath("$.metrics[2].items[0].label").value("flamengo"))
                .andExpect(jsonPath("$.metrics[2].items[0].value").value(2))
                .andExpect(jsonPath("$.metrics[3].id").value("member-interests-cloud"))
                .andExpect(jsonPath("$.metrics[3].items[?(@.label=='flamengo')].value").value(1))
                .andExpect(jsonPath("$.metrics[3].items[?(@.label=='vasco')].value").value(1));
    }
}
