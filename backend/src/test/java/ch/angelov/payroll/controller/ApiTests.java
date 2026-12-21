package ch.angelov.payroll.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.MountableFile;

// Tests the REST API (#24) from the outside, like the frontend uses it:
// the whole app starts on a random port with a throwaway Postgres (Testcontainers)
// and every test sends real HTTP requests. Skipped without Docker (e.g. inside "docker build").
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Testcontainers(disabledWithoutDocker = true)
class ApiTests {
    @Container
    static final PostgreSQLContainer postgres =
        new PostgreSQLContainer("postgres:18-trixie")
            .withCopyFileToContainer(MountableFile.forHostPath("../database/shema.sql"),
                "/docker-entrypoint-initdb.d/shema.sql");

    // Points the app at the test container instead of the compose database.
    @DynamicPropertySource
    static void database(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", postgres::getJdbcUrl);
        registry.add("spring.datasource.username", postgres::getUsername);
        registry.add("spring.datasource.password", postgres::getPassword);
    }

    private static final String PAYSLIP = "{\"rolle\":\"arbeitnehmer\",\"laDatum\":\"2026-12-25\","
        + "\"monatslohn\":6000,\"alter\":30,\"anzKinder\":2,\"freiwilligePk\":2.5}";

    @LocalServerPort int port;
    @Autowired JdbcClient jdbc;
    final HttpClient http = HttpClient.newHttpClient();
    String token; // sent with every call once set, see loginAs(...)

    // Every test starts with empty tables (payslips first, because of the foreign key).
    @BeforeEach
    void emptyTables() {
        jdbc.sql("DELETE FROM payslips").update();
        jdbc.sql("DELETE FROM users").update();
    }

    @Test
    void registerAndLogin() throws Exception {
        HttpResponse<String> registered = register("user1", "secret1");
        assertEquals(201, registered.statusCode());

        HttpResponse<String> loggedIn = login("user1", "secret1");
        assertEquals(200, loggedIn.statusCode());
        assertEquals(idOf(registered), idOf(loggedIn));
        assertTrue(loggedIn.body().contains("\"token\""));
        assertFalse(loggedIn.body().contains("secret1"));

        assertEquals(401, login("user1", "wrong-password").statusCode());
        assertEquals(401, login("nobody", "secret1").statusCode());
    }

    @Test
    void databaseStoresOnlyTheBcryptHash() throws Exception {
        register("user1", "secret1");

        String stored = jdbc.sql("SELECT password_hash FROM users WHERE username = 'user1'")
                            .query(String.class)
                            .single();
        assertTrue(stored.startsWith("$2a$14$"), stored);
        assertFalse(stored.contains("secret1"));
    }

    // bcrypt takes at most 72 bytes: 40 x "ä" is only 40 characters, but 80 bytes
    @Test
    void tooLongPasswordGives400AndNot500() throws Exception {
        register("user1", "secret1");

        assertEquals(400, register("user2", "ä".repeat(40)).statusCode());
        assertEquals(401, login("user1", "ä".repeat(40)).statusCode());
    }

    @Test
    void takenUsernameGives409AndShortPasswordGives400() throws Exception {
        register("user1", "secret1");

        assertEquals(409, register("user1", "secret2").statusCode());
        assertEquals(400, register("user2", "123").statusCode());
    }

    @Test
    void profileCanBeUpdatedAndNeverShowsThePassword() throws Exception {
        int id = loginAs("user1");
        String profile = "{\"name\":\"Muster\",\"vorname\":\"Max\",\"personalnummer\":\"42\","
            + "\"wohnort\":\"Musterstadt\",\"arbeit\":\"Beruf\",\"arbeitsplatz\":\"Firma\"}";

        assertEquals(200, call("PUT", "/users/" + id, profile).statusCode());

        HttpResponse<String> response = call("GET", "/users/" + id, null);
        assertEquals(200, response.statusCode());
        assertTrue(response.body().contains("\"wohnort\":\"Musterstadt\""));
        assertFalse(response.body().contains("secret1"));
        assertFalse(response.body().contains("password"));
    }

    @Test
    void requestWithoutValidTokenGives401() throws Exception {
        int id = idOf(register("user1", "secret1"));

        assertEquals(401, call("GET", "/users/" + id, null).statusCode()); // no token
        token = "made.up.token";
        assertEquals(401, call("GET", "/users/" + id + "/payslips", null).statusCode());
    }

    @Test
    void otherUsersDataGives403() throws Exception {
        int other = idOf(register("user2", "secret2"));
        loginAs("user1");

        assertEquals(403, call("GET", "/users/" + other, null).statusCode());
        assertEquals(403, call("GET", "/users/" + other + "/payslips", null).statusCode());
        assertEquals(403, call("DELETE", "/users/" + other + "/payslips", null).statusCode());
    }

    @Test
    void payslipCanBeCreatedListedAndDeleted() throws Exception {
        int userId = loginAs("user1");

        HttpResponse<String> created = call("POST", "/users/" + userId + "/payslips", PAYSLIP);
        assertEquals(201, created.statusCode());
        assertTrue(created.body().contains("\"laDatum\":\"2026-12-25\""));
        assertTrue(created.body().contains("\"nettolohn\":5516.0")); // calculated in Java
        int payslipId = idOf(created);

        HttpResponse<String> list = call("GET", "/users/" + userId + "/payslips", null);
        assertEquals(200, list.statusCode());
        assertEquals(payslipId, idOf(list));

        String payslip = "/users/" + userId + "/payslips/" + payslipId;
        assertEquals(204, call("DELETE", payslip, null).statusCode());
        assertEquals(404, call("DELETE", payslip, null).statusCode());
    }

    @Test
    void otherUsersPayslipCannotBeDeleted() throws Exception {
        int owner = loginAs("user1");
        int payslipId = idOf(call("POST", "/users/" + owner + "/payslips", PAYSLIP));
        int other = loginAs("user2");

        // user2 asks for user1's payslip under his own id: not his, so 404
        String payslip = "/users/" + other + "/payslips/" + payslipId;
        assertEquals(404, call("DELETE", payslip, null).statusCode());

        loginAs("user1");
        assertEquals(payslipId, idOf(call("GET", "/users/" + owner + "/payslips", null)));
    }

    @Test
    void invalidPayslipGives400() throws Exception {
        int userId = loginAs("user1");
        String negativeSalary = PAYSLIP.replace("\"monatslohn\":6000", "\"monatslohn\":-1");
        String unknownRole = PAYSLIP.replace("arbeitnehmer", "chef");
        String noAge = PAYSLIP.replace("\"alter\":30,", "");

        assertEquals(
            400, call("POST", "/users/" + userId + "/payslips", negativeSalary).statusCode());
        assertEquals(400, call("POST", "/users/" + userId + "/payslips", unknownRole).statusCode());
        assertEquals(400, call("POST", "/users/" + userId + "/payslips", noAge).statusCode());
    }

    @Test
    void allPayslipsOfAUserCanBeDeleted() throws Exception {
        int userId = loginAs("user1");
        call("POST", "/users/" + userId + "/payslips", PAYSLIP);
        call("POST", "/users/" + userId + "/payslips", PAYSLIP);

        assertEquals(204, call("DELETE", "/users/" + userId + "/payslips", null).statusCode());
        assertEquals("[]", call("GET", "/users/" + userId + "/payslips", null).body());
    }

    // ---------- helpers ----------

    private HttpResponse<String> register(String username, String password) throws Exception {
        return call("POST", "/auth/register", credentials(username, password));
    }

    private HttpResponse<String> login(String username, String password) throws Exception {
        return call("POST", "/auth/login", credentials(username, password));
    }

    private static String credentials(String username, String password) {
        return "{\"username\":\"" + username + "\",\"password\":\"" + password + "\"}";
    }

    // Registers the user (if new) and logs in: the following calls send this user's token.
    private int loginAs(String username) throws Exception {
        register(username, "secret-" + username);
        HttpResponse<String> response = login(username, "secret-" + username);
        Matcher matcher =
            Pattern.compile("\"token\"\\s*:\\s*\"([^\"]+)\"").matcher(response.body());
        assertTrue(matcher.find(), "no token in: " + response.body());
        token = matcher.group(1);
        return idOf(response);
    }

    // Sends one HTTP request to the running app, with a JSON body if json isn't null.
    private HttpResponse<String> call(String method, String path, String json) throws Exception {
        HttpRequest.Builder request =
            HttpRequest.newBuilder(URI.create("http://localhost:" + port + path));
        if (token != null) {
            request.header("Authorization", "Bearer " + token);
        }
        if (json == null) {
            request.method(method, HttpRequest.BodyPublishers.noBody());
        } else {
            request.header("Content-Type", "application/json")
                .method(method, HttpRequest.BodyPublishers.ofString(json));
        }
        return http.send(request.build(), HttpResponse.BodyHandlers.ofString());
    }

    // Reads the first "id" out of a JSON answer.
    private static int idOf(HttpResponse<String> response) {
        Matcher matcher = Pattern.compile("\"id\"\\s*:\\s*(\\d+)").matcher(response.body());
        assertTrue(matcher.find(), "no id in: " + response.body());
        return Integer.parseInt(matcher.group(1));
    }
}
