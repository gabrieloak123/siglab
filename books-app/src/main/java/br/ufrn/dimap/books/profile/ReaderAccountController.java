package br.ufrn.dimap.books.profile;

import br.ufrn.dimap.siglab.framework.profile.AccountProfile;
import br.ufrn.dimap.siglab.framework.profile.UserProfileRegistry;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.security.Principal;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Map;

@RestController
@RequestMapping("/api/account")
public class ReaderAccountController {
    private final JdbcClient jdbc;
    private final AccountProfile profile;
    private final UserProfileRegistry profiles;
    private final PasswordEncoder passwords;

    public ReaderAccountController(JdbcClient jdbc, AccountProfile profile,
                                   UserProfileRegistry profiles, PasswordEncoder passwords) {
        this.jdbc = jdbc;
        this.profile = profile;
        this.profiles = profiles;
        this.passwords = passwords;
    }

    @PostMapping(consumes = "application/json")
    @Transactional
    public ResponseEntity<AccountView> create(@Valid @RequestBody AccountCreate request) {
        String name = nonBlank(request.name());
        String email = nonBlank(request.email()).toLowerCase(Locale.ROOT);
        if (request.password().getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new IllegalArgumentException("A senha deve ter no máximo 72 bytes em UTF-8.");
        }
        Long id = jdbc.sql("""
                INSERT INTO readers (name, email, password_hash)
                VALUES (:name, :email, :passwordHash)
                RETURNING id
                """).params(Map.of("name", name, "email", email,
                        "passwordHash", passwords.encode(request.password())))
                .query(Long.class).single();
        profile.create(id, request.profile());
        return ResponseEntity.created(URI.create("/api/account"))
                .body(view(new Account(id, name, email)));
    }

    @GetMapping
    @Transactional(readOnly = true)
    public AccountView read(Principal principal) {
        return view(account(principal, false));
    }

    @GetMapping("/csrf")
    public CsrfToken csrf(CsrfToken token) {
        return token;
    }

    @PatchMapping(consumes = "application/json")
    @Transactional
    public AccountView update(Principal principal, @Valid @RequestBody AccountPatch patch) {
        Account current = account(principal, true);
        String name = patch.name() == null ? current.name() : nonBlank(patch.name());
        String email = patch.email() == null ? current.email()
                : nonBlank(patch.email()).toLowerCase(Locale.ROOT);
        jdbc.sql("UPDATE readers SET name = :name, email = :email WHERE id = :id")
                .params(Map.of("name", name, "email", email, "id", current.id())).update();
        profile.update(current.id(), patch.profile());
        return view(new Account(current.id(), name, email));
    }

    @DeleteMapping
    @Transactional
    public ResponseEntity<Void> delete(Principal principal) {
        Account current = account(principal, true);
        profiles.all().forEach(definition -> definition.beforeUserDeleted(current.id()));
        jdbc.sql("DELETE FROM readers WHERE id = :id")
                .param("id", current.id()).update();
        return ResponseEntity.noContent().build();
    }

    @ExceptionHandler(IllegalArgumentException.class)
    ResponseEntity<Map<String, String>> invalidProfile(IllegalArgumentException ex) {
        return ResponseEntity.badRequest().body(Map.of("message", ex.getMessage()));
    }

    @ExceptionHandler(DuplicateKeyException.class)
    ResponseEntity<Map<String, String>> duplicateEmail() {
        return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of("message", "E-mail já cadastrado."));
    }

    @ExceptionHandler(ReaderProfileDefinition.LastLeaderException.class)
    ResponseEntity<Map<String, String>> lastLeader(ReaderProfileDefinition.LastLeaderException ex) {
        return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of("message", ex.getMessage()));
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    ResponseEntity<Map<String, String>> dependentRecords() {
        return ResponseEntity.status(HttpStatus.CONFLICT)
                .body(Map.of("message", "A operação conflita com registros vinculados à conta."));
    }

    private Account account(Principal principal, boolean lock) {
        String sql = "SELECT id, name, email FROM readers WHERE email = :email";
        return jdbc.sql(lock ? sql + " FOR UPDATE" : sql).param("email", principal.getName())
                .query((row, index) -> new Account(
                        row.getLong("id"), row.getString("name"), row.getString("email")))
                .optional().orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED));
    }

    private AccountView view(Account account) {
        return new AccountView(account.name(), account.email(), profile.read(account.id()));
    }

    private static String nonBlank(String value) {
        if (value.isBlank()) {
            throw new IllegalArgumentException("Nome e e-mail devem ser preenchidos.");
        }
        return value.strip();
    }

    public record AccountPatch(String name, @Email String email, Map<String, Object> profile) {}

    public record AccountCreate(
            @NotBlank String name,
            @NotBlank @Email String email,
            @NotBlank @Size(min = 8, max = 72) String password,
            Map<String, Object> profile) {}

    public record AccountView(String name, String email, Map<String, Object> profile) {}

    private record Account(Long id, String name, String email) {}
}
