package io.github.snoopyzak.buzzline.ws;

import io.github.snoopyzak.buzzline.game.GameException;
import io.github.snoopyzak.buzzline.game.GameService;
import io.github.snoopyzak.buzzline.game.Views;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.ConcurrentWebSocketSessionDecorator;
import org.springframework.web.socket.handler.TextWebSocketHandler;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * One socket protocol for both roles. Client messages are small JSON objects with a "type":
 * host: {host, pin, hostKey} then start / next / skip / end / kick{playerId};
 * player: {join, pin, name} or {rejoin, pin, playerId, secret}, then answer{question, choice} and react{emoji}.
 */
@Component
public class GameSocketHandler extends TextWebSocketHandler {
    private static final Logger log = LoggerFactory.getLogger(GameSocketHandler.class);
    private static final String OUT = "out";
    private static final String BUDGET = "budget";
    private static final int MESSAGES_PER_SECOND = 20;

    private final GameService games;
    private final JsonMapper json;

    public GameSocketHandler(GameService games, JsonMapper json) {
        this.games = games;
        this.json = json;
    }

    @Override
    public void afterConnectionEstablished(WebSocketSession session) {
        // Thread-safe sends: game updates come from many threads (other players, timers).
        session.getAttributes().put(OUT, new ConcurrentWebSocketSessionDecorator(session, 5_000, 512 * 1024));
    }

    @Override
    protected void handleTextMessage(WebSocketSession raw, TextMessage message) throws Exception {
        WebSocketSession session = (WebSocketSession) raw.getAttributes().get(OUT);
        if (!withinBudget(raw)) {
            raw.close(CloseStatus.POLICY_VIOLATION.withReason("Too many messages"));
            return;
        }
        try {
            JsonNode m = json.readTree(message.getPayload());
            String type = m.path("type").asString("");
            switch (type) {
                case "host" -> games.attachHost(session, text(m, "pin"), text(m, "hostKey"));
                case "join" -> games.join(session, text(m, "pin"), text(m, "name"));
                case "rejoin" -> games.rejoin(session, text(m, "pin"), text(m, "playerId"), text(m, "secret"));
                case "answer" -> games.answer(session, m.path("question").asInt(-1), m.path("choice").asInt(-1));
                case "react" -> games.react(session, text(m, "emoji"));
                case "start", "next", "skip", "end" -> games.hostCommand(session, type, null);
                case "kick" -> games.hostCommand(session, type, text(m, "playerId"));
                case "ping" -> { }
                default -> throw new GameException("Unknown message");
            }
        } catch (GameException e) {
            send(session, Views.error(e.getMessage()));
        } catch (JacksonException e) {
            send(session, Views.error("Malformed message"));
        }
    }

    @Override
    public void afterConnectionClosed(WebSocketSession raw, CloseStatus status) {
        try {
            games.disconnected((WebSocketSession) raw.getAttributes().getOrDefault(OUT, raw));
        } catch (RuntimeException e) {
            log.warn("Cleanup after disconnect failed", e);
        }
    }

    @Override
    public void handleTransportError(WebSocketSession session, Throwable exception) {
        log.debug("Transport error on {}: {}", session.getId(), exception.getMessage());
    }

    private void send(WebSocketSession session, Object payload) throws Exception {
        if (session.isOpen()) session.sendMessage(new TextMessage(json.writeValueAsString(payload)));
    }

    private static String text(JsonNode m, String field) {
        JsonNode n = m.get(field);
        return n == null || n.isNull() ? null : n.asString();
    }

    /** A token bucket refilled every second, per connection. */
    private static boolean withinBudget(WebSocketSession session) {
        long second = System.currentTimeMillis() / 1000;
        long[] budget = (long[]) session.getAttributes().computeIfAbsent(BUDGET, k -> new long[] {second, 0});
        synchronized (budget) {
            if (budget[0] != second) {
                budget[0] = second;
                budget[1] = 0;
            }
            return ++budget[1] <= MESSAGES_PER_SECOND;
        }
    }
}
