package io.github.snoopyzak.buzzline;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.URI;
import java.net.http.HttpRequest;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class ApiTest extends IntegrationTest {

    static Map<String, Object> quiz(String title, int correctIndex) {
        return Map.of("title", title, "description", "A test", "emoji", "🧪", "questions", List.of(
                Map.of("text", "Best number?", "choices", List.of("1", "2", "3"), "correctIndex", correctIndex,
                        "timeLimit", 10),
                Map.of("text", "Yes or no?", "choices", List.of("Yes", "No"), "correctIndex", 0, "timeLimit", 5)));
    }

    @Test
    void registerLoginAndSessionCookie() {
        TestClient ada = client();
        var reg = ada.post("/api/auth/register",
                Map.of("email", "Ada@Example.com", "name", "Ada", "password", "analytical engine"));
        assertThat(reg.status()).isEqualTo(201);
        String cookie = reg.raw().headers().firstValue("set-cookie").orElseThrow();
        assertThat(cookie).contains("buzz_session=", "HttpOnly", "SameSite=Strict");
        assertThat(ada.get("/api/me").body().path("email").asString()).isEqualTo("ada@example.com");

        assertThat(client().post("/api/auth/register",
                Map.of("email", "ada@example.com", "name", "Imposter", "password", "12345678")).status())
                .isEqualTo(409);
        assertThat(client().post("/api/auth/login", Map.of("email", "ada@example.com", "password", "nope"))
                .status()).isEqualTo(401);

        TestClient again = client();
        assertThat(again.post("/api/auth/login",
                Map.of("email", "ADA@example.com", "password", "analytical engine")).status()).isEqualTo(200);
        assertThat(again.get("/api/me").status()).isEqualTo(200);
        assertThat(ada.post("/api/auth/logout", Map.of()).status()).isEqualTo(204);
        assertThat(ada.get("/api/me").status()).isEqualTo(401);
    }

    @Test
    void validationAndAuthErrorsAreJson() {
        var weak = client().post("/api/auth/register", Map.of("email", "not-an-email", "name", "", "password", "1"));
        assertThat(weak.status()).isEqualTo(400);
        assertThat(weak.body().path("error").asString()).contains("email", "name", "password");

        var anonymous = client().get("/api/quizzes");
        assertThat(anonymous.status()).isEqualTo(401);
        assertThat(anonymous.body().path("error").asString()).isEqualTo("Please sign in first");
    }

    @Test
    void staleCookieDoesNotBlockSigningIn() {
        TestClient c = client();
        signedIn("Grace");
        var r = c.sendRaw(HttpRequest.newBuilder(URI.create(c.url("/api/auth/login")))
                .header("Content-Type", "application/json")
                .header("Cookie", "buzz_session=garbage.token.here")
                .POST(HttpRequest.BodyPublishers.ofString(
                        "{\"email\":\"grace@example.com\",\"password\":\"correct horse battery\"}")));
        assertThat(r.status()).isEqualTo(200);
    }

    @Test
    void demoAccountsAreOneClick() {
        TestClient c = client();
        var r = c.post("/api/auth/demo", Map.of());
        assertThat(r.status()).isEqualTo(201);
        assertThat(r.body().path("name").asString()).matches("[A-Za-z ]+ \\d{4}");
        assertThat(c.get("/api/quizzes").status()).isEqualTo(200);
    }

    @Test
    void quizCrudIsPrivateToItsOwner() {
        TestClient ada = signedIn("Ada");
        TestClient bob = signedIn("Bob");

        var created = ada.post("/api/quizzes", quiz("Numbers", 2));
        assertThat(created.status()).isEqualTo(201);
        String id = created.body().path("id").asString();
        assertThat(created.body().path("questions").size()).isEqualTo(2);

        var list = ada.get("/api/quizzes").body();
        assertThat(list.size()).isEqualTo(1);
        assertThat(list.get(0).path("questionCount").asInt()).isEqualTo(2);

        var updated = ada.put("/api/quizzes/" + id, quiz("Numbers v2", 0));
        assertThat(updated.status()).isEqualTo(200);
        assertThat(updated.body().path("title").asString()).isEqualTo("Numbers v2");
        assertThat(updated.body().path("questions").get(0).path("correctIndex").asInt()).isZero();

        assertThat(bob.get("/api/quizzes/" + id).status()).isEqualTo(404);
        assertThat(bob.put("/api/quizzes/" + id, quiz("Mine now", 0)).status()).isEqualTo(404);
        assertThat(bob.delete("/api/quizzes/" + id).status()).isEqualTo(404);
        assertThat(bob.post("/api/games", Map.of("quizId", id)).status()).isEqualTo(404);

        var bad = ada.post("/api/quizzes", quiz("Broken", 3));
        assertThat(bad.status()).isEqualTo(400);
        assertThat(bad.body().path("error").asString()).contains("correct answer");

        assertThat(ada.delete("/api/quizzes/" + id).status()).isEqualTo(204);
        assertThat(ada.get("/api/quizzes").body().size()).isZero();
    }

    @Test
    void libraryIsPublicAndCanBeCopied() {
        var library = client().get("/api/library");
        assertThat(library.status()).isEqualTo(200);
        assertThat(library.body().size()).isEqualTo(4);
        String spaceId = null;
        for (var q : library.body()) {
            if (q.path("title").asString().equals("Space Explorers")) spaceId = q.path("id").asString();
        }
        assertThat(spaceId).isNotNull();

        TestClient ada = signedIn("Ada");
        var full = ada.get("/api/quizzes/" + spaceId).body();
        assertThat(full.path("library").asBoolean()).isTrue();
        assertThat(full.path("mine").asBoolean()).isFalse();

        var copy = ada.post("/api/quizzes/" + spaceId + "/copy", Map.of());
        assertThat(copy.status()).isEqualTo(201);
        assertThat(copy.body().path("mine").asBoolean()).isTrue();
        assertThat(copy.body().path("questions").size()).isEqualTo(full.path("questions").size());
    }

    @Test
    void prometheusMetricsAreExposed() {
        var r = client().get("/actuator/prometheus");
        assertThat(r.status()).isEqualTo(200);
        assertThat(r.raw().body()).contains("buzzline_games_active", "jvm_memory_used_bytes");
    }
}
