package br.ufrn.dimap.siglab.service;

import br.ufrn.dimap.siglab.fan.FanMembership;
import br.ufrn.dimap.siglab.fan.FanMembershipRepository;
import br.ufrn.dimap.siglab.fan.FanProfileDefinition;
import br.ufrn.dimap.siglab.model.FanGroup;
import br.ufrn.dimap.siglab.model.User;
import br.ufrn.dimap.siglab.repository.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.List;
import java.util.Optional;

import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class FanGroupServiceTest {
    @Mock FanGroupRepository groups;
    @Mock FanMembershipRepository members;
    @Mock FanProfileDefinition fanProfile;
    @Mock UserRepository users;
    @Mock GroupInviteRepository invites;
    @Mock PasswordEncoder encoder;
    @Mock ApplicationEventPublisher events;

    @Test void deleteRemovesMembershipsAndCancelsInvitesBeforeDeletingGroup() {
        FanGroupService service = new FanGroupService(groups, members, fanProfile, users, invites, encoder, events);
        FanGroup group = FanGroup.builder().group_id("g1").name("Grupo 1").build();
        User user = User.builder().id(7L).email("leader@example.org").password("hash").build();
        FanMembership membership = new FanMembership(user, group, true);
        when(groups.existsById("g1")).thenReturn(true);
        when(users.findByEmail("leader@example.org")).thenReturn(Optional.of(user));
        when(fanProfile.hasRole(7L, "g1", FanProfileDefinition.ROLE_LEADER)).thenReturn(true);
        when(encoder.matches("pw", "hash")).thenReturn(true);
        when(members.findByIdGroupId("g1")).thenReturn(List.of(membership));

        service.deleteById("g1", "leader@example.org", "pw");

        InOrder order = inOrder(invites, members, groups);
        order.verify(invites).deleteByGroupId("g1");
        order.verify(members).deleteAll(List.of(membership));
        order.verify(groups).deleteById("g1");
    }
}
