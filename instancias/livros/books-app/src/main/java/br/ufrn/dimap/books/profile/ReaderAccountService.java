package br.ufrn.dimap.books.profile;

import br.ufrn.dimap.siglab.framework.profile.AccountProfile;
import br.ufrn.dimap.siglab.framework.profile.UserProfileRegistry;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class ReaderAccountService {
    private final JdbcClient jdbc;
    private final AccountProfile profile;
    private final UserProfileRegistry profiles;
    private final PasswordEncoder passwords;

    public ReaderAccountService(JdbcClient jdbc, AccountProfile profile,
                                UserProfileRegistry profiles, PasswordEncoder passwords) {
        this.jdbc = jdbc;
        this.profile = profile;
        this.profiles = profiles;
        this.passwords = passwords;
    }

    @Transactional
    public AccountView create(String requestedName, String requestedEmail, String password,
                              Map<String, Object> attributes) {
        String name = nonBlank(requestedName);
        String email = nonBlank(requestedEmail).toLowerCase(Locale.ROOT);
        if (password.getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new IllegalArgumentException("A senha deve ter no máximo 72 bytes em UTF-8.");
        }
        Long id = jdbc.sql("""
                INSERT INTO readers (name, email, password_hash)
                VALUES (:name, :email, :passwordHash)
                RETURNING id
                """).params(Map.of("name", name, "email", email,
                        "passwordHash", passwords.encode(password)))
                .query(Long.class).single();
        profile.create(id, attributes);
        return view(new Account(id, name, email));
    }

    @Transactional(readOnly = true)
    public AccountView read(String currentEmail) {
        return view(account(currentEmail, false));
    }

    @Transactional
    public AccountView update(String currentEmail, String requestedName, String requestedEmail,
                              Map<String, Object> attributes) {
        Account current = account(currentEmail, true);
        String name = requestedName == null ? current.name() : nonBlank(requestedName);
        String email = requestedEmail == null ? current.email()
                : nonBlank(requestedEmail).toLowerCase(Locale.ROOT);
        jdbc.sql("UPDATE readers SET name = :name, email = :email WHERE id = :id")
                .params(Map.of("name", name, "email", email, "id", current.id())).update();
        profile.update(current.id(), attributes);
        return view(new Account(current.id(), name, email));
    }

    @Transactional
    public void delete(String currentEmail) {
        Account current = account(currentEmail, true);
        profiles.all().forEach(definition -> definition.beforeUserDeleted(current.id()));
        jdbc.sql("DELETE FROM readers WHERE id = :id")
                .param("id", current.id()).update();
    }

    private Account account(String email, boolean lock) {
        String sql = "SELECT id, name, email FROM readers WHERE email = :email";
        return jdbc.sql(lock ? sql + " FOR UPDATE" : sql).param("email", email)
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

    public record AccountView(String name, String email, Map<String, Object> profile) {}

    private record Account(Long id, String name, String email) {}
}
