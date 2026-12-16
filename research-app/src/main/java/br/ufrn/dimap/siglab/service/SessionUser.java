package br.ufrn.dimap.siglab.service;

import br.ufrn.dimap.siglab.exception.AuthenticationRequiredException;
import br.ufrn.dimap.siglab.model.User;
import br.ufrn.dimap.siglab.repository.UserRepository;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Component;

import java.util.Optional;

@Component
public class SessionUser {
    private static final String USER_ID = "userId";
    private static final String COOKIE = "JSESSIONID";
    private final UserRepository users;

    public SessionUser(UserRepository users) { this.users = users; }

    public Optional<User> find(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        if (session == null || !(session.getAttribute(USER_ID) instanceof Long id)) return Optional.empty();
        return users.findById(id);
    }

    public Optional<User> current(HttpServletRequest request) {
        return find(request);
    }

    public User require(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        if (session == null || !(session.getAttribute(USER_ID) instanceof Long id))
            throw new AuthenticationRequiredException("Entre para continuar.");
        return users.findById(id).orElseThrow(() -> new AuthenticationRequiredException("Sessão inválida."));
    }

    public void create(HttpServletRequest request, User user) {
        HttpSession old = request.getSession(false);
        if (old != null) old.invalidate();
        request.getSession(true).setAttribute(USER_ID, user.getId());
    }

    public ResponseCookie clear(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        if (session != null) session.invalidate();
        return ResponseCookie.from(COOKIE, "")
                .httpOnly(true).secure(request.isSecure()).sameSite("Lax").path("/").maxAge(0).build();
    }
}
