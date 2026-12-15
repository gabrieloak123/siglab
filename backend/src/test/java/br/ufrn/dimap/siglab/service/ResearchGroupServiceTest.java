package br.ufrn.dimap.siglab.service;

import org.springframework.context.ApplicationEventPublisher;
import br.ufrn.dimap.siglab.framework.recommendation.RecommendationChange;
import br.ufrn.dimap.siglab.exception.GroupMustHaveLeaderException;
import br.ufrn.dimap.siglab.model.ResearchGroup;
import br.ufrn.dimap.siglab.model.User;
import br.ufrn.dimap.siglab.repository.*;
import br.ufrn.dimap.siglab.research.ResearchMembership;
import br.ufrn.dimap.siglab.research.ResearchMembershipId;
import br.ufrn.dimap.siglab.research.ResearchMembershipRepository;
import br.ufrn.dimap.siglab.research.ResearchProfileDefinition;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ResearchGroupServiceTest {
    @Mock ResearchGroupRepository groups;
    @Mock ResearchMembershipRepository members;
    @Mock ResearchProfileDefinition research;
    @Mock UserRepository users;
    @Mock GroupInviteRepository invites;
    @Mock PasswordEncoder encoder;
    @Mock InterestService interests;
    @Mock ApplicationEventPublisher events;

    @Test void publishesGroupChangeAfterSaving() {
        String[] fields = {"IA", "Robótica", "Visão"};
        ResearchGroup group = ResearchGroup.builder().group_id("lab").name("Lab").research_fields(fields).build();
        when(interests.three(fields)).thenReturn(fields);
        when(groups.saveAndFlush(group)).thenReturn(group);
        new ResearchGroupService(groups, members, research, users, invites, encoder, interests, events).save(group);
        InOrder order = inOrder(groups, events);
        order.verify(groups).saveAndFlush(group);
        order.verify(events).publishEvent(new RecommendationChange(RecommendationChange.Kind.GROUP_CHANGED, "lab", null));
    }

    @Test void refusesToDemoteTheLastLeader() {
        var group = ResearchGroup.builder().group_id("lab").build();
        var user = User.builder().id(1L).email("leader@example.com").build();
        var membership = new ResearchMembership(user, group, true);
        when(groups.findForUpdate("lab")).thenReturn(Optional.of(group));
        when(users.findByEmail("leader@example.com")).thenReturn(Optional.of(user));
        when(members.existsById(new ResearchMembershipId(1L, "lab"))).thenReturn(true);
        when(research.changeRoles(1L, "lab", Set.of(ResearchProfileDefinition.ROLE_MEMBER)))
                .thenThrow(new GroupMustHaveLeaderException("O grupo deve manter pelo menos um líder."));

        var service = new ResearchGroupService(groups, members, research, users, invites, encoder, interests, events);
        assertThrows(GroupMustHaveLeaderException.class,
                () -> service.setMemberLeadership("lab", "leader@example.com", false));
    }
}
