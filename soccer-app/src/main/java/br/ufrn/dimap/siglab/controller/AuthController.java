package br.ufrn.dimap.siglab.controller;

import br.ufrn.dimap.siglab.dto.*;
import br.ufrn.dimap.siglab.fan.FanUserResponse;
import br.ufrn.dimap.siglab.fan.FanUserViewAssembler;
import br.ufrn.dimap.siglab.model.User;
import br.ufrn.dimap.siglab.service.AuthService;
import br.ufrn.dimap.siglab.service.SessionUser;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/auth")
@CrossOrigin(origins = "*")
public class AuthController {
    private final AuthService auth;
    private final SessionUser session;
    private final FanUserViewAssembler fanUsers;

    public AuthController(AuthService auth, SessionUser session, FanUserViewAssembler fanUsers) {
        this.auth = auth;
        this.session = session;
        this.fanUsers = fanUsers;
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
                .<ResponseEntity<?>>map(user -> ResponseEntity.ok(fanUsers.toResponse(user)))
                .orElseGet(() -> ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("message", "Não autenticado")));
    }

    @PostMapping("/google/link")
    public ResponseEntity<?> linkGoogle(@Valid @RequestBody GooglePreviewRequest request, HttpServletRequest servletRequest) {
        return authenticated(auth.linkGoogle(session.require(servletRequest), request.credential()), servletRequest);
    }

    @PostMapping("/logout")
    public ResponseEntity<?> logout(HttpServletRequest request) {
        return ResponseEntity.ok().header(HttpHeaders.SET_COOKIE, session.clear(request).toString())
                .body(Map.of("message", "Sessão encerrada"));
    }

    private ResponseEntity<FanUserResponse> authenticated(User user, HttpServletRequest request) {
        session.create(request, user);
        return ResponseEntity.ok(fanUsers.toResponse(user));
    }
}
