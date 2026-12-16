package br.ufrn.dimap.siglab.fan;

import br.ufrn.dimap.siglab.framework.recommendation.RecommendationChange;
import br.ufrn.dimap.siglab.model.User;
import br.ufrn.dimap.siglab.repository.FanGroupRepository;
import br.ufrn.dimap.siglab.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationEventPublisher;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class FanProfileDefinitionTest {
    private final UserRepository users = mock(UserRepository.class);
    private final FanProfileRepository profiles = mock(FanProfileRepository.class);
    private final ApplicationEventPublisher events = mock(ApplicationEventPublisher.class);
    private final FanProfileDefinition definition = new FanProfileDefinition(
            users, profiles, mock(FanGroupRepository.class), mock(FanMembershipRepository.class), events);

    @Test
    void keepsOmittedAttributesAndClearsOnlyTheExplicitList() {
        var existing = existingProfile();
        when(profiles.save(existing)).thenReturn(existing);

        var updated = definition.writeFromAccount(10L, Map.of("followed_leagues", List.of()));

        assertEquals("Sport", updated.attributes().get("favorite_team"));
        assertArrayEquals(new String[]{"Bahia"}, (String[]) updated.attributes().get("followed_teams"));
        assertArrayEquals(new String[0], (String[]) updated.attributes().get("followed_leagues"));
        verify(events).publishEvent(new RecommendationChange(RecommendationChange.Kind.PROFILE_CHANGED, "10", 10L));
    }

    @Test
    void rejectsAnInvalidListBeforeSavingOrPublishing() {
        existingProfile();

        assertThrows(IllegalArgumentException.class,
                () -> definition.writeFromAccount(10L, Map.of("followed_teams", List.of(42))));
        verify(profiles, never()).save(any());
        verifyNoInteractions(events);
    }

    private FanProfile existingProfile() {
        var user = User.builder().id(10L).build();
        var existing = FanProfile.builder().userId(10L).user(user).favoriteTeam("Sport")
                .followedTeams(new String[]{"Bahia"}).followedLeagues(new String[]{"Série A"}).build();
        when(users.findById(10L)).thenReturn(Optional.of(user));
        when(profiles.findById(10L)).thenReturn(Optional.of(existing));
        return existing;
    }
}
