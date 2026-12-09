package br.ufrn.dimap.siglab.service;

import br.ufrn.dimap.siglab.dto.GoogleLoginRequest;
import br.ufrn.dimap.siglab.dto.GooglePreviewResponse;
import br.ufrn.dimap.siglab.dto.RegistrationRequest;
import br.ufrn.dimap.siglab.exception.AccessDeniedException;
import br.ufrn.dimap.siglab.exception.AuthenticationRequiredException;
import br.ufrn.dimap.siglab.exception.ConflictException;
import br.ufrn.dimap.siglab.fan.FanProfileDefinition;
import br.ufrn.dimap.siglab.framework.profile.UserProfileRegistry;
import br.ufrn.dimap.siglab.integration.GoogleIdentityProvider;
import br.ufrn.dimap.siglab.model.User;
import br.ufrn.dimap.siglab.repository.UserRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.util.Map;
import java.util.UUID;

@Service
public class AuthService {
    private final UserRepository users;
    private final UserService userService;
    private final GoogleIdentityProvider google;
    private final PasswordEncoder encoder;
    private final UserProfileRegistry profiles;

    public AuthService(UserRepository users, UserService userService, GoogleIdentityProvider google,
                       PasswordEncoder encoder, UserProfileRegistry profiles) {
        this.users = users;
        this.userService = userService;
        this.google = google;
        this.encoder = encoder;
        this.profiles = profiles;
    }

    public User register(RegistrationRequest request) {
        User user = userService.save(User.builder()
                .name(request.name().trim())
                .email(request.email().trim())
                .password(request.password())
                .build());

        profiles.require(FanProfileDefinition.KEY).write(user.getId(), Map.of(
                "favorite_team", request.favoriteTeam(),
                "followed_teams", request.followedTeams() == null ? new String[0] : request.followedTeams(),
                "followed_leagues", request.followedLeagues() == null ? new String[0] : request.followedLeagues()));
        return user;
    }

    public User login(String email, String password) {
        User user = users.findByEmailIgnoreCase(email.trim())
                .orElseThrow(() -> new AuthenticationRequiredException("Credenciais inválidas."));
        if (!encoder.matches(password, user.getPassword()))
            throw new AuthenticationRequiredException("Credenciais inválidas.");
        return user;
    }

    public User google(GoogleLoginRequest request) {
        var identity = google.verify(request.credential());
        return users.findByGoogleSubject(identity.subject()).orElseGet(() -> {
            if (users.existsByEmailIgnoreCase(identity.email()))
                throw new ConflictException("Já existe uma conta com este e-mail. Entre com senha antes de vincular Google.");
            String favoriteTeam = request.favoriteTeam() == null || request.favoriteTeam().isBlank()
                    ? "Não informado" : request.favoriteTeam().trim();
            String level = identity.hostedDomain() == null || identity.hostedDomain().isBlank()
                    ? "NAO_VERIFICADO" : "INSTITUCIONAL";

            User created = userService.save(User.builder()
                    .name(identity.name())
                    .email(identity.email())
                    .password(UUID.randomUUID().toString())
                    .googleSubject(identity.subject())
                    .institutionalDomain(identity.hostedDomain())
                    .verificationLevel(level)
                    .build());

            profiles.require(FanProfileDefinition.KEY).write(created.getId(), Map.of(
                    "favorite_team", favoriteTeam,
                    "followed_teams", request.followedTeams() == null ? new String[0] : request.followedTeams(),
                    "followed_leagues", request.followedLeagues() == null ? new String[0] : request.followedLeagues()));
            return created;
        });
    }

    public GooglePreviewResponse previewGoogle(String credential) {
        var identity = google.verify(credential);
        boolean existing = users.findByGoogleSubject(identity.subject()).isPresent();
        return new GooglePreviewResponse(existing, identity.name(), identity.email(), identity.hostedDomain());
    }

    public User linkGoogle(User current, String credential) {
        var identity = google.verify(credential);
        if (!current.getEmail().equalsIgnoreCase(identity.email()))
            throw new AccessDeniedException("A conta Google deve usar o mesmo e-mail da conta atual.");
        users.findByGoogleSubject(identity.subject()).ifPresent(existing -> {
            if (!existing.getId().equals(current.getId()))
                throw new ConflictException("Conta Google já vinculada a outro usuário.");
        });
        current.setGoogleSubject(identity.subject());
        current.setInstitutionalDomain(identity.hostedDomain());
        if (identity.hostedDomain() != null && !identity.hostedDomain().isBlank())
            current.setVerificationLevel("INSTITUCIONAL");
        return users.save(current);
    }
}
