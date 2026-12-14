package io.github.snoopyzak.buzzline;

import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.simple.JdbcClient;

/**
 * Boots the whole app on a random port against a real PostgreSQL (DATABASE_URL, see README),
 * and talks to it over HTTP and WebSockets like the browser does.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
abstract class IntegrationTest {
    @LocalServerPort
    int port;

    @Autowired
    JdbcClient jdbc;

    @BeforeEach
    void cleanDatabase() {
        jdbc.sql("DELETE FROM game_results").update();
        jdbc.sql("DELETE FROM quizzes WHERE owner_id IS NOT NULL").update();
        jdbc.sql("DELETE FROM users").update();
    }

    TestClient client() {
        return new TestClient(port);
    }

    TestClient signedIn(String name) {
        TestClient c = client();
        var r = c.post("/api/auth/register", java.util.Map.of(
                "email", name.toLowerCase() + "@example.com", "name", name, "password", "correct horse battery"));
        if (r.status() != 201) throw new AssertionError("register failed: " + r.status() + " " + r.body());
        return c;
    }
}
