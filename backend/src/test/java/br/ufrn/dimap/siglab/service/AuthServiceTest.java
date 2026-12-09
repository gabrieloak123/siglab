package br.ufrn.dimap.siglab.service;

import br.ufrn.dimap.siglab.dto.GoogleLoginRequest;
import br.ufrn.dimap.siglab.dto.RegistrationRequest;
import br.ufrn.dimap.siglab.fan.FanProfileDefinition;
import br.ufrn.dimap.siglab.framework.profile.UserProfileRegistry;
import br.ufrn.dimap.siglab.integration.GoogleIdentityClient;
import br.ufrn.dimap.siglab.model.User;
import br.ufrn.dimap.siglab.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {
    @Mock UserRepository users;
    @Mock UserService userService;
    @Mock GoogleIdentityClient google;
    @Mock PasswordEncoder encoder;
    @Mock UserProfileRegistry profiles;
    @Mock FanProfileDefinition fanProfile;
    AuthService service;

    @BeforeEach void setup() { service = new AuthService(users, userService, google, encoder, profiles); }

    @Test void registerCreatesUserAndStoresFanProfile() {
        User saved = User.builder().id(10L).name("Fan").email("f@example.org").build();
        when(userService.save(any(User.class))).thenReturn(saved);
        when(profiles.require(FanProfileDefinition.KEY)).thenReturn(fanProfile);

        User result = service.register(new RegistrationRequest("Fan", "f@example.org", "senha-forte", "Flamengo", new String[]{"Palmeiras"}, new String[]{"Brasileirão"}));

        assertEquals(10L, result.getId());
        verify(fanProfile).write(eq(10L), argThat(map -> "Flamengo".equals(map.get("favorite_team"))));
    }

    @Test void previewGoogleDoesNotCreateUser() {
        when(google.verify("cred")).thenReturn(new GoogleIdentityClient.Identity("sub-1", "f@example.org", "Fan", "ufrn.br"));
        when(users.findByGoogleSubject("sub-1")).thenReturn(Optional.empty());

        var preview = service.previewGoogle("cred");

        assertFalse(preview.existingUser());
        assertEquals("f@example.org", preview.email());
        verify(users, never()).save(any());
    }

    @Test void googleLoginCreatesInstitutionalUser() {
        when(google.verify("cred")).thenReturn(new GoogleIdentityClient.Identity("sub-1", "f@example.org", "Fan", "ufrn.br"));
        when(users.findByGoogleSubject("sub-1")).thenReturn(Optional.empty());
        when(users.existsByEmailIgnoreCase("f@example.org")).thenReturn(false);
        when(userService.save(any(User.class))).thenAnswer(inv -> { User u = inv.getArgument(0); u.setId(55L); return u; });
        when(profiles.require(FanProfileDefinition.KEY)).thenReturn(fanProfile);

        User result = service.google(new GoogleLoginRequest("cred", "Flamengo", new String[]{"Vasco"}, new String[]{"Libertadores"}));

        assertEquals("INSTITUCIONAL", result.getVerificationLevel());
        verify(fanProfile).write(eq(55L), any(Map.class));
    }
}
