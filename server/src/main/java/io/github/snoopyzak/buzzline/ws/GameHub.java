package io.github.snoopyzak.buzzline.ws;

import java.io.IOException;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import tools.jackson.databind.json.JsonMapper;

/** Who is connected to which game. Sends JSON snapshots to host screens and to individual phones. */
@Component
public class GameHub {
    private static final Logger log = LoggerFactory.getLogger(GameHub.class);

    public static final String ATTR_PIN = "pin";
    public static final String ATTR_ROLE = "role";
    public static final String ATTR_PLAYER = "player";

    private record PlayerKey(String pin, String playerId) {}

    private final Map<String, Set<WebSocketSession>> hosts = new ConcurrentHashMap<>();
    private final Map<PlayerKey, WebSocketSession> players = new ConcurrentHashMap<>();
    private final JsonMapper json;

    public GameHub(JsonMapper json) {
        this.json = json;
    }

    public void attachHost(String pin, WebSocketSession session) {
        session.getAttributes().put(ATTR_PIN, pin);
        session.getAttributes().put(ATTR_ROLE, "host");
        hosts.computeIfAbsent(pin, k -> ConcurrentHashMap.newKeySet()).add(session);
    }

    /** Binds a phone to a player; an older connection for the same player (another tab) is closed. */
    public void attachPlayer(String pin, String playerId, WebSocketSession session) {
        session.getAttributes().put(ATTR_PIN, pin);
        session.getAttributes().put(ATTR_ROLE, "player");
        session.getAttributes().put(ATTR_PLAYER, playerId);
        WebSocketSession old = players.put(new PlayerKey(pin, playerId), session);
        if (old != null && old != session) {
            old.getAttributes().remove(ATTR_PLAYER);
            close(old, CloseStatus.POLICY_VIOLATION.withReason("Opened somewhere else"));
        }
    }

    /** Forgets a closed session. Returns the player id it belonged to, if it was the player's current one. */
    public String detach(WebSocketSession session) {
        String pin = (String) session.getAttributes().get(ATTR_PIN);
        if (pin == null) return null;
        if ("host".equals(session.getAttributes().get(ATTR_ROLE))) {
            Set<WebSocketSession> set = hosts.get(pin);
            if (set != null) set.remove(session);
            return null;
        }
        String playerId = (String) session.getAttributes().get(ATTR_PLAYER);
        if (playerId != null && players.remove(new PlayerKey(pin, playerId), session)) return playerId;
        return null;
    }

    public void toHosts(String pin, Object message) {
        Set<WebSocketSession> set = hosts.get(pin);
        if (set == null || set.isEmpty()) return;
        String text = json.writeValueAsString(message);
        for (WebSocketSession s : set) send(s, text);
    }

    public void toPlayer(String pin, String playerId, Object message) {
        WebSocketSession s = players.get(new PlayerKey(pin, playerId));
        if (s != null && message != null) send(s, json.writeValueAsString(message));
    }

    public void send(WebSocketSession session, Object message) {
        send(session, json.writeValueAsString(message));
    }

    public void closePlayer(String pin, String playerId, Object farewell) {
        WebSocketSession s = players.remove(new PlayerKey(pin, playerId));
        if (s == null) return;
        s.getAttributes().remove(ATTR_PLAYER);
        send(s, json.writeValueAsString(farewell));
        close(s, CloseStatus.NORMAL);
    }

    public void closeGame(String pin) {
        Set<WebSocketSession> set = hosts.remove(pin);
        if (set != null) set.forEach(s -> close(s, CloseStatus.GOING_AWAY));
        players.entrySet().removeIf(e -> {
            if (!e.getKey().pin().equals(pin)) return false;
            close(e.getValue(), CloseStatus.GOING_AWAY);
            return true;
        });
    }

    public int connectedPlayers() {
        return players.size();
    }

    public int connectedHosts() {
        return hosts.values().stream().mapToInt(Set::size).sum();
    }

    private static void send(WebSocketSession session, String text) {
        if (!session.isOpen()) return;
        try {
            session.sendMessage(new TextMessage(text));
        } catch (IOException | IllegalStateException e) {
            log.debug("Dropping message to {}: {}", session.getId(), e.getMessage());
        }
    }

    private static void close(WebSocketSession session, CloseStatus status) {
        try {
            if (session.isOpen()) session.close(status);
        } catch (IOException ignored) {
            // already gone
        }
    }
}
