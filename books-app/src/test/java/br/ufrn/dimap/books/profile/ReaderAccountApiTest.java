package br.ufrn.dimap.books.profile;

import br.ufrn.dimap.books.BooksApplication;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.simple.JdbcClient;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

@SpringBootTest(classes = BooksApplication.class, webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@EnabledIfEnvironmentVariable(named = "BOOKS_DATABASE_URL", matches = ".+")
class ReaderAccountApiTest {
    private static final String PASSWORD = "reader-fixture-password";

    @LocalServerPort
    private int port;

    @Autowired
    private JdbcClient jdbc;

    private final HttpClient http = HttpClient.newHttpClient();
    private final String fixture = UUID.randomUUID().toString();
    private final String email = fixture + "@example.test";
    private final String group = "profile-test-" + fixture;
    private Long bookId;

    @AfterEach
    void deleteFixtures() {
        jdbc.sql("DELETE FROM book_groups WHERE id = :group").param("group", group).update();
        jdbc.sql("DELETE FROM readers WHERE email = :email").param("email", email).update();
        if (bookId != null) {
            jdbc.sql("DELETE FROM books WHERE id = :id").param("id", bookId).update();
        }
    }

    @Test
    void accountCrudPreservesOmittedFavoritesAndRollsBackInvalidChanges() throws Exception {
        bookId = jdbc.sql("""
                INSERT INTO books (title, primary_genre) VALUES ('Obra de teste', 'Fantasia')
                RETURNING id
                """).query(Long.class).single();

        assertEquals(401, request("GET", null, null, false).statusCode());
        assertEquals(400, create("""
                {"favoriteBookIds": [%d, %d]}
                """.formatted(bookId, Long.MAX_VALUE)).statusCode());
        assertEquals(401, request("GET", null, null, true).statusCode());

        var created = create("""
                {"favoriteBookIds":[%d], "favoriteGenres":[" Fantasia "]}
                """.formatted(bookId));
        assertEquals(201, created.statusCode());
        assertEquals("/api/account", created.headers().firstValue("Location").orElseThrow());
        assertFalse(created.body().contains("password"));
        assertEquals(409, create("{}").statusCode());

        var read = request("GET", null, null, true);
        assertEquals(200, read.statusCode());
        assertEquals(List.of("Fantasia"), JsonPath.read(read.body(), "$.profile.favoriteGenres"));

        assertEquals(403, request("PATCH", "{\"name\":\"Outro nome\"}", null, true).statusCode());
        var updated = request("PATCH", """
                {"name":"Ana Atualizada","profile":{"favoriteGenres":[]}}
                """, csrf(), true);
        assertEquals(200, updated.statusCode());
        assertEquals("Ana Atualizada", JsonPath.read(updated.body(), "$.name"));
        assertEquals(List.of(), JsonPath.read(updated.body(), "$.profile.favoriteGenres"));
        Number favoriteBook = JsonPath.read(updated.body(), "$.profile.favoriteBookIds[0]");
        assertEquals(bookId.longValue(), favoriteBook.longValue());

        var invalid = request("PATCH", """
                {"name":"Não deve persistir","profile":{"favoriteBookIds":[],"favoriteAuthorIds":[%d]}}
                """.formatted(Long.MAX_VALUE), csrf(), true);
        assertEquals(400, invalid.statusCode());
        var persisted = request("GET", null, null, true);
        assertEquals("Ana Atualizada", JsonPath.read(persisted.body(), "$.name"));
        Number persistedBook = JsonPath.read(persisted.body(), "$.profile.favoriteBookIds[0]");
        assertEquals(bookId.longValue(), persistedBook.longValue());

        assertEquals(204, request("DELETE", null, csrf(), true).statusCode());
        assertEquals(401, request("GET", null, null, true).statusCode());
    }

    @Test
    void accountDeleteProtectsLastLeader() throws Exception {
        assertEquals(201, create("{}").statusCode());
        jdbc.sql("INSERT INTO book_groups (id, name) VALUES (:group, 'Grupo de teste')")
                .param("group", group).update();
        jdbc.sql("""
                INSERT INTO book_group_members (group_id, reader_id, is_leader)
                SELECT :group, id, true FROM readers WHERE email = :email
                """).param("group", group).param("email", email).update();

        var blocked = request("DELETE", null, csrf(), true);
        assertEquals(409, blocked.statusCode());
        assertEquals("O grupo deve manter pelo menos um líder.",
                JsonPath.read(blocked.body(), "$.message"));
        assertEquals(200, request("GET", null, null, true).statusCode());
    }

    private HttpResponse<String> create(String profile) throws Exception {
        return request("POST", """
                {"name":"Ana","email":"%s","password":"%s","profile":%s}
                """.formatted(email, PASSWORD, profile), csrf(), false);
    }

    private Csrf csrf() throws Exception {
        var response = http.send(HttpRequest.newBuilder(uri("/csrf")).GET().build(),
                HttpResponse.BodyHandlers.ofString());
        assertEquals(200, response.statusCode());
        String cookie = response.headers().firstValue("Set-Cookie").orElseThrow().split(";", 2)[0];
        return new Csrf(cookie, JsonPath.read(response.body(), "$.headerName"),
                JsonPath.read(response.body(), "$.token"));
    }

    private HttpResponse<String> request(String method, String body, Csrf csrf, boolean authenticated)
            throws Exception {
        var request = HttpRequest.newBuilder(uri(""));
        if (body != null) {
            request.header("Content-Type", "application/json");
        }
        if (csrf != null) {
            request.header("Cookie", csrf.cookie()).header(csrf.header(), csrf.token());
        }
        if (authenticated) {
            String credentials = Base64.getEncoder().encodeToString(
                    (email + ":" + PASSWORD).getBytes(StandardCharsets.UTF_8));
            request.header("Authorization", "Basic " + credentials);
        }
        return http.send(request.method(method, body == null
                ? HttpRequest.BodyPublishers.noBody()
                : HttpRequest.BodyPublishers.ofString(body)).build(), HttpResponse.BodyHandlers.ofString());
    }

    private URI uri(String suffix) {
        return URI.create("http://localhost:" + port + "/api/account" + suffix);
    }

    private record Csrf(String cookie, String header, String token) {}
}
