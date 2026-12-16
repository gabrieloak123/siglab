package br.ufrn.dimap.siglab.service;

import br.ufrn.dimap.siglab.controller.GroupDashboardController;
import br.ufrn.dimap.siglab.framework.profile.ProfileSnapshot;
import br.ufrn.dimap.siglab.model.Coluna;
import br.ufrn.dimap.siglab.model.Post;
import br.ufrn.dimap.siglab.model.Tarefa;
import br.ufrn.dimap.siglab.model.User;
import br.ufrn.dimap.siglab.repository.ColunaRepository;
import br.ufrn.dimap.siglab.repository.PostRepository;
import br.ufrn.dimap.siglab.repository.TarefaRepository;
import br.ufrn.dimap.siglab.repository.UserRepository;
import br.ufrn.dimap.siglab.research.ResearchMembershipRepository;
import br.ufrn.dimap.siglab.research.ResearchProfileDefinition;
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
    void ranksCurrentMembersByCompletedAssignedTasks() throws Exception {
        var users = mock(UserRepository.class);
        var memberships = mock(ResearchMembershipRepository.class);
        var research = mock(ResearchProfileDefinition.class);
        var columns = mock(ColunaRepository.class);
        var tasks = mock(TarefaRepository.class);
        var posts = mock(PostRepository.class);
        var ana = User.builder().id(1L).name("Ana").build();
        var bia = User.builder().id(2L).name("Bia").build();
        when(users.findById(1L)).thenReturn(Optional.of(ana));
        when(research.isMember(1L, "lab")).thenReturn(true);
        when(memberships.findUsersByGroupId("lab")).thenReturn(List.of(ana, bia));
        when(research.read(1L)).thenReturn(Optional.of(new ProfileSnapshot(1L, Map.of("interest_areas", new String[0]))));
        when(research.read(2L)).thenReturn(Optional.of(new ProfileSnapshot(2L, Map.of("interest_areas", new String[0]))));
        when(columns.findByIdGrupoPesquisaOrderByOrdemAsc("lab")).thenReturn(List.of(
                Coluna.builder().id(10L).nome("A fazer").build(),
                Coluna.builder().id(20L).nome("Concluído").build()));
        when(tasks.findByIdGrupo("lab")).thenReturn(List.of(
                task(20L, 1L), task(20L, 2L), task(20L, 2L),
                task(10L, 1L), task(20L, 99L), task(20L, null)));

        var dashboard = new SiglabDashboardConfiguration()
                .siglabDashboard(memberships, research, columns, tasks, posts);
        var controller = new GroupDashboardController(new SessionUser(users), research, dashboard);
        var mvc = MockMvcBuilders.standaloneSetup(controller).build();

        mvc.perform(get("/api/research-groups/lab/dashboard").sessionAttr("userId", 1L))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.metrics[3].id").value("members-by-completed-tasks"))
                .andExpect(jsonPath("$.metrics[3].items.length()").value(2))
                .andExpect(jsonPath("$.metrics[3].items[0].label").value("Bia"))
                .andExpect(jsonPath("$.metrics[3].items[0].value").value(2))
                .andExpect(jsonPath("$.metrics[3].items[1].label").value("Ana"))
                .andExpect(jsonPath("$.metrics[3].items[1].value").value(1));
    }

    @Test
    void reportsPostCountsByTypeForTheRequestedGroup() throws Exception {
        var users = mock(UserRepository.class);
        var memberships = mock(ResearchMembershipRepository.class);
        var research = mock(ResearchProfileDefinition.class);
        var columns = mock(ColunaRepository.class);
        var tasks = mock(TarefaRepository.class);
        var posts = mock(PostRepository.class);
        when(users.findById(1L)).thenReturn(Optional.of(User.builder().id(1L).build()));
        when(research.isMember(1L, "lab")).thenReturn(true);
        when(posts.findByGroupIdOrderByCreatedAtDesc("lab")).thenReturn(List.of(
                Post.builder().postType("ARTIGO").build(),
                Post.builder().postType("OUTROS").build(),
                Post.builder().postType("ARTIGO").build()));
        var dashboard = new SiglabDashboardConfiguration()
                .siglabDashboard(memberships, research, columns, tasks, posts);
        var mvc = MockMvcBuilders.standaloneSetup(
                new GroupDashboardController(new SessionUser(users), research, dashboard)).build();

        mvc.perform(get("/api/research-groups/lab/dashboard").sessionAttr("userId", 1L))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.metrics[4].id").value("posts-by-type"))
                .andExpect(jsonPath("$.metrics[4].items[0].label").value("Artigo"))
                .andExpect(jsonPath("$.metrics[4].items[0].value").value(2))
                .andExpect(jsonPath("$.metrics[4].items[1].label").value("Outros"))
                .andExpect(jsonPath("$.metrics[4].items[1].value").value(1));
    }

    @Test
    void countsEachTagOncePerPost() throws Exception {
        var users = mock(UserRepository.class);
        var memberships = mock(ResearchMembershipRepository.class);
        var research = mock(ResearchProfileDefinition.class);
        var columns = mock(ColunaRepository.class);
        var tasks = mock(TarefaRepository.class);
        var posts = mock(PostRepository.class);
        when(users.findById(1L)).thenReturn(Optional.of(User.builder().id(1L).build()));
        when(research.isMember(1L, "lab")).thenReturn(true);
        when(posts.findByGroupIdOrderByCreatedAtDesc("lab")).thenReturn(List.of(
                Post.builder().tags(new String[]{" Java ", "JAVA", "Spring", ""}).build(),
                Post.builder().tags(new String[]{"java"}).build(),
                Post.builder().build()));
        var dashboard = new SiglabDashboardConfiguration()
                .siglabDashboard(memberships, research, columns, tasks, posts);
        var mvc = MockMvcBuilders.standaloneSetup(
                new GroupDashboardController(new SessionUser(users), research, dashboard)).build();

        mvc.perform(get("/api/research-groups/lab/dashboard").sessionAttr("userId", 1L))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.metrics[5].id").value("post-tags-cloud"))
                .andExpect(jsonPath("$.metrics[5].items.length()").value(2))
                .andExpect(jsonPath("$.metrics[5].items[0].label").value("java"))
                .andExpect(jsonPath("$.metrics[5].items[0].value").value(2))
                .andExpect(jsonPath("$.metrics[5].items[1].label").value("spring"))
                .andExpect(jsonPath("$.metrics[5].items[1].value").value(1));
    }

    @Test
    void countsEachInterestOncePerMember() throws Exception {
        var users = mock(UserRepository.class);
        var memberships = mock(ResearchMembershipRepository.class);
        var research = mock(ResearchProfileDefinition.class);
        var columns = mock(ColunaRepository.class);
        var tasks = mock(TarefaRepository.class);
        var posts = mock(PostRepository.class);
        when(users.findById(1L)).thenReturn(Optional.of(User.builder().id(1L).build()));
        when(research.isMember(1L, "lab")).thenReturn(true);
        var m1 = User.builder().id(10L).build();
        var m2 = User.builder().id(11L).build();
        var m3 = User.builder().id(12L).build();
        when(memberships.findUsersByGroupId("lab")).thenReturn(List.of(m1, m2, m3));
        when(research.read(10L)).thenReturn(Optional.of(new ProfileSnapshot(10L, Map.of("interest_areas", new String[]{" Redes ", "REDES", "Sistemas distribuídos"}))));
        when(research.read(11L)).thenReturn(Optional.of(new ProfileSnapshot(11L, Map.of("interest_areas", new String[]{"redes", ""}))));
        when(research.read(12L)).thenReturn(Optional.of(new ProfileSnapshot(12L, Map.of())));
        var dashboard = new SiglabDashboardConfiguration()
                .siglabDashboard(memberships, research, columns, tasks, posts);
        var mvc = MockMvcBuilders.standaloneSetup(
                new GroupDashboardController(new SessionUser(users), research, dashboard)).build();

        mvc.perform(get("/api/research-groups/lab/dashboard").sessionAttr("userId", 1L))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.metrics[6].id").value("member-interests-cloud"))
                .andExpect(jsonPath("$.metrics[6].items.length()").value(2))
                .andExpect(jsonPath("$.metrics[6].items[0].label").value("redes"))
                .andExpect(jsonPath("$.metrics[6].items[0].value").value(2))
                .andExpect(jsonPath("$.metrics[6].items[1].label").value("sistemas distribuídos"))
                .andExpect(jsonPath("$.metrics[6].items[1].value").value(1));
    }

    private Tarefa task(Long columnId, Long assigneeId) {
        return Tarefa.builder().idColuna(columnId).idAtribuidoA(assigneeId).build();
    }
}
