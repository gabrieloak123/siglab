package br.ufrn.dimap.siglab.service;

import org.springframework.context.ApplicationEventPublisher;
import br.ufrn.dimap.siglab.dto.GoogleLoginRequest;
import br.ufrn.dimap.siglab.dto.RegistrationRequest;
import br.ufrn.dimap.siglab.framework.profile.AccountProfile;
import br.ufrn.dimap.siglab.integration.GoogleIdentityClient;
import br.ufrn.dimap.siglab.model.User;
import br.ufrn.dimap.siglab.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.List;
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
    @Mock AccountProfile profiles;
    AuthService service;

    @BeforeEach void setup() { service = new AuthService(users, userService, google, encoder, profiles, mock(ApplicationEventPublisher.class)); }

    @Test void registersWithoutScholarAuthorId() {
        var manual = Map.<String, Object>of("interest_areas", List.of("IA", "Robótica", "Visão"));
        when(userService.save(any(User.class))).thenAnswer(invocation -> {
            User u = invocation.getArgument(0); u.setId(7L); return u;
        });

        User created = service.register(new RegistrationRequest("Ada", "ada@lab.org", "secret", manual));

        assertEquals(7L, created.getId());
        verify(profiles).create(7L, manual);
    }

    @Test void existingGoogleAccountKeepsItsProfile() {
        User existing = User.builder().id(8L).googleSubject("sub").build();
        when(google.verify("credential")).thenReturn(
                new GoogleIdentityClient.Identity("sub", "ada@ufrn.br", "Ada", "ufrn.br"));
        when(users.findByGoogleSubject("sub")).thenReturn(Optional.of(existing));

        assertSame(existing, service.google(new GoogleLoginRequest("credential", Map.of("department", "outdated"))));
        verifyNoInteractions(profiles);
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
        var manual = Map.<String, Object>of("interest_areas", List.of("IA", "Robótica", "Visão"));
        when(google.verify("credential")).thenReturn(new GoogleIdentityClient.Identity("sub", "ada@ufrn.br", "Ada", "ufrn.br"));
        when(users.findByGoogleSubject("sub")).thenReturn(Optional.empty());
        when(userService.save(any(User.class))).thenAnswer(invocation -> { User u = invocation.getArgument(0); u.setId(8L); return u; });

        User created = service.google(new GoogleLoginRequest("credential", manual));

        assertEquals("INSTITUCIONAL", created.getVerificationLevel());
        assertEquals("ufrn.br", created.getInstitutionalDomain());
        verify(profiles).create(8L, manual);
    }
}
