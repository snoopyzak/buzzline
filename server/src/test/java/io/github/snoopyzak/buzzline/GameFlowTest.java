package io.github.snoopyzak.buzzline;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;

/** Plays real games over real WebSockets: one host screen, a few phones. */
class GameFlowTest extends IntegrationTest {

    private record Hosted(TestClient host, String quizId, String pin, String hostKey, JsonNode quiz) {}

    private Hosted host(Map<String, Object> quiz) {
        TestClient host = signedIn("Host");
        JsonNode created = host.post("/api/quizzes", quiz).body();
        String quizId = created.path("id").asString();
        var game = host.post("/api/games", Map.of("quizId", quizId));
        assertThat(game.status()).isEqualTo(201);
        return new Hosted(host, quizId, game.body().path("pin").asString(),
                game.body().path("hostKey").asString(), created);
    }

    @Test
    void aWholeGameFromLobbyToPodium() {
        Hosted h = host(ApiTest.quiz("Live quiz", 2));
        assertThat(h.pin()).matches("\\d{6}");
        var info = client().get("/api/games/" + h.pin()).body();
        assertThat(info.path("title").asString()).isEqualTo("Live quiz");
        assertThat(client().get("/api/games/000000").status()).isEqualTo(404);

        TestClient.Socket screen = client().socket();
        screen.send(Map.of("type", "host", "pin", h.pin(), "hostKey", h.hostKey()));
        assertThat(screen.awaitPhase("host", "LOBBY").path("players").size()).isZero();

        TestClient.Socket intruder = client().socket();
        intruder.send(Map.of("type", "host", "pin", h.pin(), "hostKey", "guess"));
        assertThat(intruder.awaitType("error").path("message").asString()).contains("not the host");
        intruder.send(Map.of("type", "start"));
        assertThat(intruder.awaitType("error").path("message").asString()).contains("Only the host");

        TestClient.Socket ada = client().socket();
        ada.send(Map.of("type", "join", "pin", h.pin(), "name", "Ada"));
        JsonNode welcome = ada.awaitType("welcome");
        String adaId = welcome.path("playerId").asString();
        assertThat(ada.awaitPhase("player", "LOBBY").path("me").path("name").asString()).isEqualTo("Ada");

        TestClient.Socket bob = client().socket();
        bob.send(Map.of("type", "join", "pin", h.pin(), "name", "ada"));
        assertThat(bob.awaitType("error").path("message").asString()).contains("already has that name");
        bob.send(Map.of("type", "join", "pin", h.pin(), "name", "Bob"));
        bob.awaitType("welcome");
        assertThat(screen.await(m -> m.path("players").size() == 2).path("players").get(1).path("name").asString())
                .isEqualTo("Bob");

        // Players can't drive the game.
        bob.send(Map.of("type", "start"));
        assertThat(bob.awaitType("error").path("message").asString()).contains("Only the host");

        // Lobby reactions float up on the big screen.
        ada.send(Map.of("type", "react", "emoji", "🔥"));
        assertThat(screen.awaitType("reaction").path("name").asString()).isEqualTo("Ada");

        screen.send(Map.of("type", "start"));
        JsonNode q1 = ada.awaitPhase("player", "QUESTION");
        assertThat(q1.path("question").path("choices").size()).isEqualTo(3);
        assertThat(q1.path("question").path("endsAt").asLong()).isGreaterThan(q1.path("now").asLong());
        bob.awaitPhase("player", "QUESTION");

        ada.send(Map.of("type", "answer", "question", 0, "choice", 2));
        assertThat(screen.await(m -> m.path("answered").asInt() == 1)).isNotNull();
        bob.send(Map.of("type", "answer", "question", 0, "choice", 0));

        // Everyone answered, so the reveal comes straight away.
        JsonNode reveal = screen.awaitPhase("host", "REVEAL");
        assertThat(reveal.path("reveal").path("correctIndex").asInt()).isEqualTo(2);
        assertThat(reveal.path("reveal").path("counts").toString()).isEqualTo("[1,0,1]");
        assertThat(reveal.path("leaderboard").get(0).path("name").asString()).isEqualTo("Ada");
        JsonNode adaResult = ada.awaitPhase("player", "REVEAL").path("result");
        assertThat(adaResult.path("correct").asBoolean()).isTrue();
        assertThat(adaResult.path("points").asInt()).isBetween(900, 1000);
        assertThat(bob.awaitPhase("player", "REVEAL").path("result").path("correct").asBoolean()).isFalse();

        // Ada's phone drops and comes back.
        ada.close();
        screen.await(m -> m.path("players").size() == 2 && !m.path("players").get(0).path("connected").asBoolean());
        TestClient.Socket adaAgain = client().socket();
        adaAgain.send(Map.of("type", "rejoin", "pin", h.pin(), "playerId", adaId,
                "secret", welcome.path("secret").asString()));
        adaAgain.awaitType("welcome");
        assertThat(adaAgain.awaitPhase("player", "REVEAL").path("me").path("score").asInt()).isGreaterThan(0);

        screen.send(Map.of("type", "next"));
        screen.awaitPhase("host", "LEADERBOARD");
        screen.send(Map.of("type", "next"));
        screen.awaitPhase("host", "QUESTION");
        adaAgain.send(Map.of("type", "answer", "question", 1, "choice", 0));
        screen.await(m -> "QUESTION".equals(m.path("phase").asString()) && m.path("answered").asInt() == 1);
        screen.send(Map.of("type", "skip")); // host closes the question early
        screen.awaitPhase("host", "REVEAL");
        screen.send(Map.of("type", "next")); // last question: straight to the podium
        JsonNode podium = adaAgain.awaitPhase("player", "FINISHED");
        assertThat(podium.path("podium").get(0).path("name").asString()).isEqualTo("Ada");
        assertThat(podium.path("me").path("rank").asInt()).isEqualTo(1);

        // The result is saved for the host's history page.
        JsonNode history = h.host().get("/api/history").body();
        assertThat(history.size()).isEqualTo(1);
        assertThat(history.get(0).path("playerCount").asInt()).isEqualTo(2);
        assertThat(history.get(0).path("podium").get(0).path("name").asString()).isEqualTo("Ada");
        assertThat(history.get(0).path("hardest").path("index").asInt()).isEqualTo(0);
        assertThat(history.get(0).path("averageAccuracy").asDouble()).isEqualTo(0.5);
    }

    @Test
    void theClockRevealsTheAnswerWhenTimeRunsOut() {
        Hosted h = host(Map.of("title", "Quick", "emoji", "⏱️", "questions", List.of(
                Map.of("text", "Fast?", "choices", List.of("Yes", "No"), "correctIndex", 0, "timeLimit", 5))));
        TestClient.Socket screen = client().socket();
        screen.send(Map.of("type", "host", "pin", h.pin(), "hostKey", h.hostKey()));
        TestClient.Socket ada = client().socket();
        ada.send(Map.of("type", "join", "pin", h.pin(), "name", "Ada"));
        ada.awaitType("welcome");
        screen.send(Map.of("type", "start"));
        screen.awaitPhase("host", "QUESTION");
        long started = System.currentTimeMillis();
        JsonNode reveal = screen.await(m -> "REVEAL".equals(m.path("phase").asString()));
        assertThat(System.currentTimeMillis() - started).isBetween(4_000L, 8_000L);
        assertThat(reveal.path("reveal").path("answered").asInt()).isZero();
        ada.send(Map.of("type", "answer", "question", 0, "choice", 0));
        assertThat(ada.awaitType("error").path("message").asString()).isEqualTo("Time's up!");
    }

    @Test
    void hostCanKickAPlayer() {
        Hosted h = host(ApiTest.quiz("Kick test", 0));
        TestClient.Socket screen = client().socket();
        screen.send(Map.of("type", "host", "pin", h.pin(), "hostKey", h.hostKey()));
        TestClient.Socket troll = client().socket();
        troll.send(Map.of("type", "join", "pin", h.pin(), "name", "Troll"));
        String id = troll.awaitType("welcome").path("playerId").asString();
        screen.send(Map.of("type", "kick", "playerId", id));
        assertThat(troll.awaitType("kicked").path("message").asString()).contains("removed");
        assertThat(screen.await(m -> "host".equals(m.path("type").asString()) && m.path("players").isEmpty()))
                .isNotNull();
    }
}
