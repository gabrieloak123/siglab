package br.ufrn.dimap.siglab.service;

import br.ufrn.dimap.siglab.dto.GoogleLoginRequest;
import br.ufrn.dimap.siglab.dto.RegistrationRequest;
import br.ufrn.dimap.siglab.framework.profile.UserProfileRegistry;
import br.ufrn.dimap.siglab.integration.GoogleIdentityClient;
import br.ufrn.dimap.siglab.model.User;
import br.ufrn.dimap.siglab.repository.UserRepository;
import br.ufrn.dimap.siglab.research.ResearchProfileDefinition;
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
    @Mock ResearchProfileDefinition research;
    AuthService service;

    @BeforeEach void setup() { service = new AuthService(users, userService, google, encoder, profiles); }

    @Test void registersWithoutScholarAuthorId() {
        String[] manual = {"IA", "Robótica", "Visão"};
        when(userService.save(any(User.class))).thenAnswer(invocation -> {
            User u = invocation.getArgument(0); u.setId(7L); return u;
        });
        when(profiles.require(ResearchProfileDefinition.KEY)).thenReturn(research);

        User created = service.register(new RegistrationRequest("Ada", "ada@lab.org", "secret", null, manual));

        assertEquals(7L, created.getId());
        verify(research).write(7L, Map.of("interest_areas", manual));
    }

    @Test void rejectsScholarAuthorIdBeforeOrcidAuthentication() {
        assertThrows(IllegalArgumentException.class, () -> service.register(
                new RegistrationRequest("Ada", "ada@lab.org", "secret", "scholar-id", new String[]{"IA", "Robótica", "Visão"})));
        verifyNoInteractions(userService);
    }

    @Test void rejectsWrongPassword() {
        when(users.findByEmailIgnoreCase("a@b.com")).thenReturn(Optional.of(User.builder().email("a@b.com").password("hash").build()));
        when(encoder.matches("wrong", "hash")).thenReturn(false);
        assertThrows(SecurityException.class, () -> service.login("a@b.com", "wrong"));
    }

    @Test void linksOnlyTheSameVerifiedGoogleEmail() {
        User current = User.builder().id(3L).email("one@lab.org").build();
        when(google.verify("credential")).thenReturn(new GoogleIdentityClient.Identity("google-sub", "other@lab.org", "Outro", null));
        assertThrows(SecurityException.class, () -> service.linkGoogle(current, "credential"));
        verify(users, never()).save(any());
    }

    @Test void linksGoogleSubjectToCurrentUser() {
        User current = User.builder().id(3L).email("one@lab.org").build();
        when(google.verify("credential")).thenReturn(new GoogleIdentityClient.Identity("google-sub", "one@lab.org", "Um", null));
        when(users.findByGoogleSubject("google-sub")).thenReturn(Optional.empty());
        when(users.save(current)).thenReturn(current);
        assertEquals("google-sub", service.linkGoogle(current, "credential").getGoogleSubject());
    }

    @Test void previewsGoogleIdentityWithoutSearchingScholar() {
        when(google.verify("credential")).thenReturn(new GoogleIdentityClient.Identity("sub", "ada@ufrn.br", "Ada", "ufrn.br"));
        when(users.findByGoogleSubject("sub")).thenReturn(Optional.empty());
        var preview = service.previewGoogle("credential");
        assertFalse(preview.existingUser());
        assertEquals("Ada", preview.name());
        assertEquals("ada@ufrn.br", preview.email());
    }

    @Test void marksManagedGoogleAccountAsInstitutional() {
        String[] manual = {"IA", "Robótica", "Visão"};
        when(google.verify("credential")).thenReturn(new GoogleIdentityClient.Identity("sub", "ada@ufrn.br", "Ada", "ufrn.br"));
        when(users.findByGoogleSubject("sub")).thenReturn(Optional.empty());
        when(userService.save(any(User.class))).thenAnswer(invocation -> { User u = invocation.getArgument(0); u.setId(8L); return u; });
        when(profiles.require(ResearchProfileDefinition.KEY)).thenReturn(research);

        User created = service.google(new GoogleLoginRequest("credential", null, manual));

        assertEquals("INSTITUCIONAL", created.getVerificationLevel());
        assertEquals("ufrn.br", created.getInstitutionalDomain());
        verify(research).write(8L, Map.of("interest_areas", manual));
    }
}
