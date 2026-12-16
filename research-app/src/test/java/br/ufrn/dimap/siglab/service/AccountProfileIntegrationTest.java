package br.ufrn.dimap.siglab.service;

import org.springframework.context.ApplicationEventPublisher;
import br.ufrn.dimap.siglab.dto.AccountResponse;
import br.ufrn.dimap.siglab.dto.RegistrationRequest;
import br.ufrn.dimap.siglab.dto.UpdateUserRequest;
import br.ufrn.dimap.siglab.framework.profile.AccountProfile;
import br.ufrn.dimap.siglab.framework.profile.ProfileSnapshot;
import br.ufrn.dimap.siglab.framework.profile.UserProfileDefinition;
import br.ufrn.dimap.siglab.framework.profile.UserProfileRegistry;
import br.ufrn.dimap.siglab.integration.GoogleIdentityProvider;
import br.ufrn.dimap.siglab.model.User;
import br.ufrn.dimap.siglab.repository.UserRepository;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.aop.framework.ProxyFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.SingleConnectionDataSource;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.transaction.annotation.AnnotationTransactionAttributeSource;
import org.springframework.transaction.interceptor.TransactionInterceptor;
import org.springframework.transaction.support.TransactionTemplate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.Mockito.doCallRealMethod;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class AccountProfileIntegrationTest {
    private SingleConnectionDataSource database;
    private AuthService auth;
    private UserService accounts;
    private AccountProfile profile;

    @BeforeEach
    void setUp() throws SQLException {
        var connection = DriverManager.getConnection(
                System.getenv().getOrDefault("SPRING_DATASOURCE_URL", "jdbc:postgresql://localhost:5433/siglab"),
                System.getenv().getOrDefault("SPRING_DATASOURCE_USERNAME", "siglab"),
                System.getenv().getOrDefault("SPRING_DATASOURCE_PASSWORD", ""));
        database = new SingleConnectionDataSource(connection, true);
        var jdbc = new JdbcTemplate(database);
        jdbc.execute("""
            CREATE TEMP TABLE account_test (
                id bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
                name text NOT NULL, email text NOT NULL UNIQUE, password text NOT NULL
            );
            CREATE TEMP TABLE department_test (
                user_id bigint PRIMARY KEY REFERENCES account_test(id), department text NOT NULL
            );
            """);

        var definition = mock(UserProfileDefinition.class);
        doCallRealMethod().when(definition).writeFromAccount(anyLong(), anyMap());
        when(definition.key()).thenReturn("staff");
        when(definition.read(anyLong())).thenAnswer(call -> jdbc.query(
                "SELECT department FROM department_test WHERE user_id = ?",
                (row, index) -> new ProfileSnapshot(call.getArgument(0),
                        Map.of("department", row.getString("department"))), call.<Long>getArgument(0))
                .stream().findFirst());
        when(definition.write(anyLong(), anyMap())).thenAnswer(call -> {
            long id = call.getArgument(0);
            Map<String, Object> values = call.getArgument(1);
            if (values.size() != 1 || !(values.get("department") instanceof String department)) {
                throw new IllegalArgumentException("department deve ser um texto.");
            }
            jdbc.update("""
                INSERT INTO department_test VALUES (?, ?)
                ON CONFLICT (user_id) DO UPDATE SET department = EXCLUDED.department
                """, id, department);
            return new ProfileSnapshot(id, values);
        });

        var users = mock(UserRepository.class);
        when(users.save(any(User.class))).thenAnswer(call -> {
            User user = call.getArgument(0);
            if (user.getId() == null) {
                user.setId(jdbc.queryForObject(
                        "INSERT INTO account_test(name, email, password) VALUES (?, ?, ?) RETURNING id",
                        Long.class, user.getName(), user.getEmail(), user.getPassword()));
            } else {
                jdbc.update("UPDATE account_test SET name = ?, email = ?, password = ? WHERE id = ?",
                        user.getName(), user.getEmail(), user.getPassword(), user.getId());
            }
            return user;
        });
        when(users.findById(anyLong())).thenAnswer(call -> jdbc.query(
                "SELECT * FROM account_test WHERE id = ?",
                (row, index) -> User.builder().id(row.getLong("id")).name(row.getString("name"))
                        .email(row.getString("email")).password(row.getString("password")).build(),
                call.<Long>getArgument(0)).stream().findFirst());
        var registry = new UserProfileRegistry(List.of(definition));
        profile = new AccountProfile(registry, "staff");
        var transactions = new DataSourceTransactionManager(database);
        var encoder = new BCryptPasswordEncoder(4);
        accounts = new UserService(users, encoder, mock(IndexingQueue.class),
                new TransactionTemplate(transactions), registry, profile, mock(ApplicationEventPublisher.class));
        var proxy = new ProxyFactory(new AuthService(users, accounts, mock(GoogleIdentityProvider.class), encoder, profile, mock(ApplicationEventPublisher.class)));
        proxy.addAdvice(new TransactionInterceptor(transactions, new AnnotationTransactionAttributeSource()));
        auth = (AuthService) proxy.getProxy();
    }

    @AfterEach
    void closeDatabase() {
        if (database != null) database.destroy();
    }

    @Test
    void createsAndEditsAnAccountWithTheConfiguredStaffProfile() {
        User user = auth.register(new RegistrationRequest("Ada", "ada@lab.org", "secret",
                Map.of("department", "Pesquisa")));

        User renamed = accounts.update(user.getId(),
                new UpdateUserRequest("Ada Lima", "ada@lab.org", null, null));
        assertEquals("Ada Lima", renamed.getName());
        assertEquals(Map.of("department", "Pesquisa"), AccountResponse.from(renamed, profile).profile());

        User updated = accounts.update(user.getId(), new UpdateUserRequest(
                "Ada Lima", "ada@lab.org", null, Map.of("department", "Engenharia")));
        assertEquals(Map.of("department", "Engenharia"), AccountResponse.from(updated, profile).profile());
    }

    @Test
    void rollsBackTheAccountWhenTheProfileRejectsItsAttributes() {
        assertThrows(IllegalArgumentException.class, () ->
                auth.register(new RegistrationRequest("Ada", "ada@lab.org", "secret", Map.of("department", 42))));

        assertTrue(accounts.findById(1L).isEmpty());
    }
}
