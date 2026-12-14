package io.github.snoopyzak.buzzline;

import java.net.CookieManager;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.WebSocket;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.function.Predicate;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** A browser stand-in: an HTTP client with its own cookie jar, plus WebSocket helpers. */
final class TestClient {
    static final JsonMapper JSON = JsonMapper.builder().build();

    record Response(int status, JsonNode body, HttpResponse<String> raw) {}

    private final String base;
    private final HttpClient http;

    TestClient(int port) {
        this.base = "http://localhost:" + port;
        this.http = HttpClient.newBuilder().cookieHandler(new CookieManager()).build();
    }

    Response get(String path) {
        return send(HttpRequest.newBuilder(URI.create(base + path)).GET());
    }

    Response post(String path, Object body) {
        return send(json(path, body).POST(HttpRequest.BodyPublishers.ofString(JSON.writeValueAsString(body))));
    }

    Response put(String path, Object body) {
        return send(json(path, body).PUT(HttpRequest.BodyPublishers.ofString(JSON.writeValueAsString(body))));
    }

    Response delete(String path) {
        return send(HttpRequest.newBuilder(URI.create(base + path)).DELETE());
    }

    Response sendRaw(HttpRequest.Builder request) {
        return send(request);
    }

    String url(String path) {
        return base + path;
    }

    private HttpRequest.Builder json(String path, Object body) {
        return HttpRequest.newBuilder(URI.create(base + path)).header("Content-Type", "application/json");
    }

    private Response send(HttpRequest.Builder request) {
        try {
            HttpResponse<String> r = http.send(request.timeout(Duration.ofSeconds(10)).build(),
                    HttpResponse.BodyHandlers.ofString());
            String text = r.body().strip();
            JsonNode body = text.startsWith("{") || text.startsWith("[") ? JSON.readTree(text) : null;
            return new Response(r.statusCode(), body, r);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    Socket socket() {
        return new Socket(base.replace("http", "ws") + "/ws");
    }

    /** A WebSocket that queues every JSON message it receives. */
    static final class Socket implements WebSocket.Listener {
        private final LinkedBlockingQueue<JsonNode> inbox = new LinkedBlockingQueue<>();
        private final StringBuilder partial = new StringBuilder();
        private final WebSocket ws;
        volatile boolean closed;

        Socket(String url) {
            this.ws = HttpClient.newHttpClient().newWebSocketBuilder().buildAsync(URI.create(url), this).join();
        }

        void send(Object message) {
            ws.sendText(JSON.writeValueAsString(message), true).join();
        }

        /** Waits for the next message matching the predicate, skipping others. */
        JsonNode await(Predicate<JsonNode> match) {
            long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(10);
            List<JsonNode> skipped = new ArrayList<>();
            try {
                while (System.nanoTime() < deadline) {
                    JsonNode m = inbox.poll(100, TimeUnit.MILLISECONDS);
                    if (m == null) continue;
                    if (match.test(m)) return m;
                    skipped.add(m);
                }
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            throw new AssertionError("No matching message. Saw: " + skipped);
        }

        JsonNode awaitType(String type) {
            return await(m -> type.equals(m.path("type").asString()));
        }

        JsonNode awaitPhase(String type, String phase) {
            return await(m -> type.equals(m.path("type").asString()) && phase.equals(m.path("phase").asString()));
        }

        void close() {
            ws.sendClose(WebSocket.NORMAL_CLOSURE, "bye").join();
        }

        @Override
        public CompletionStage<?> onText(WebSocket webSocket, CharSequence data, boolean last) {
            partial.append(data);
            if (last) {
                inbox.add(JSON.readTree(partial.toString()));
                partial.setLength(0);
            }
            webSocket.request(1);
            return null;
        }

        @Override
        public CompletionStage<?> onClose(WebSocket webSocket, int statusCode, String reason) {
            closed = true;
            return null;
        }
    }
}
