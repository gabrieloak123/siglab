package br.ufrn.dimap.siglab.controller;

import br.ufrn.dimap.siglab.dto.*;
import br.ufrn.dimap.siglab.model.User;
import br.ufrn.dimap.siglab.framework.profile.AccountProfile;
import br.ufrn.dimap.siglab.service.AuthService;
import br.ufrn.dimap.siglab.service.OrcidService;
import br.ufrn.dimap.siglab.service.SessionUser;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;

import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Base64;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

@RestController
@RequestMapping("/api/auth")
@CrossOrigin(origins = "*")
public class AuthController {
    private final AuthService auth;
    private final SessionUser session;
    private final OrcidService orcid;
    private final AccountProfile accountProfile;
    private final Map<String, PendingOrcid> pending = new ConcurrentHashMap<>();
    private final String frontendBaseUrl;

    public AuthController(AuthService auth, SessionUser session, OrcidService orcid,
                          AccountProfile accountProfile,
                          @Value("${app.frontend-base-url:http://localhost:3000}") String frontendBaseUrl) {
        this.auth = auth; this.session = session; this.orcid = orcid; this.accountProfile = accountProfile;
        this.frontendBaseUrl = frontendBaseUrl;
    }

    @PostMapping("/register")
    public ResponseEntity<?> register(@Valid @RequestBody RegistrationRequest request, HttpServletRequest servletRequest) {
        return authenticated(auth.register(request), servletRequest);
    }

    @PostMapping("/login")
    public ResponseEntity<?> login(@Valid @RequestBody LoginRequest request, HttpServletRequest servletRequest) {
        return authenticated(auth.login(request.email(), request.password()), servletRequest);
    }

    @PostMapping("/google")
    public ResponseEntity<?> google(@Valid @RequestBody GoogleLoginRequest request, HttpServletRequest servletRequest) {
        return authenticated(auth.google(request), servletRequest);
    }

    @PostMapping("/google/preview")
    public GooglePreviewResponse googlePreview(@Valid @RequestBody GooglePreviewRequest request) {
        return auth.previewGoogle(request.credential());
    }

    @GetMapping("/me")
    public ResponseEntity<?> me(HttpServletRequest request) {
        return session.current(request)
                .<ResponseEntity<?>>map(user -> ResponseEntity.ok(AccountResponse.from(user, accountProfile)))
                .orElseGet(() -> ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("message","Não autenticado")));
    }

    @PostMapping("/google/link")
    public ResponseEntity<?> linkGoogle(@Valid @RequestBody GooglePreviewRequest request, HttpServletRequest servletRequest) {
        return authenticated(auth.linkGoogle(session.require(servletRequest), request.credential()), servletRequest);
    }

    @PostMapping("/logout")
    public ResponseEntity<?> logout(HttpServletRequest request) {
        return ResponseEntity.ok().header(HttpHeaders.SET_COOKIE, session.clear(request).toString())
                .body(Map.of("message","Sessão encerrada"));
    }

    @GetMapping("/orcid/status")
    public Map<String, Boolean> orcidStatus() { return Map.of("configured", orcid.configured()); }

    @GetMapping("/orcid/start")
    public ResponseEntity<?> orcidStart(HttpServletRequest request) {
        User user = session.require(request);
        if (!orcid.configured()) return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).body(Map.of("message","ORCID não configurado"));
        String state = UUID.randomUUID().toString();
        pending.put(state, new PendingOrcid(user.getId(), System.currentTimeMillis() + Duration.ofMinutes(10).toMillis()));
        return ResponseEntity.status(HttpStatus.FOUND).location(URI.create(orcid.authorizationUrl(state))).build();
    }

    @GetMapping("/orcid/callback")
    public ResponseEntity<Void> orcidCallback(@RequestParam String code, @RequestParam String state) {
        PendingOrcid entry = pending.remove(state);
        String redirect = frontendBaseUrl + "/?orcid=";
        if (entry == null || entry.expiresAt < System.currentTimeMillis()) return redirect(redirect + "error&reason=" + enc("Sessão ORCID expirada."));
        try { orcid.link(entry.userId, code); return redirect(redirect + "ok"); }
        catch (Exception ex) { return redirect(redirect + "error&reason=" + enc(ex.getMessage())); }
    }

    private ResponseEntity<AccountResponse> authenticated(User user, HttpServletRequest request) {
        session.create(request, user);
        return ResponseEntity.ok(AccountResponse.from(user, accountProfile));
    }
    private ResponseEntity<Void> redirect(String location) { return ResponseEntity.status(HttpStatus.FOUND).location(URI.create(location)).build(); }
    private String enc(String text) { return URLEncoder.encode(text == null ? "Falha ORCID" : text, StandardCharsets.UTF_8); }
    private record PendingOrcid(Long userId, long expiresAt) {}
}
