package io.github.snoopyzak.buzzline.config;

import java.time.Clock;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

/** Fixed-window limiter keyed by client address; enough to blunt credential stuffing and sign-up spam. */
public final class RateLimiter {
    private record Window(long start, AtomicInteger count) {}

    private final int limit;
    private final long windowMillis;
    private final Clock clock;
    private final ConcurrentHashMap<String, Window> windows = new ConcurrentHashMap<>();

    public RateLimiter(int limit, long windowMillis, Clock clock) {
        this.limit = limit;
        this.windowMillis = windowMillis;
        this.clock = clock;
    }

    public void check(String key) {
        long now = clock.millis();
        Window w = windows.compute(key, (k, old) ->
                old == null || now - old.start() >= windowMillis ? new Window(now, new AtomicInteger()) : old);
        if (w.count().incrementAndGet() > limit) {
            throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS, "Too many attempts, try again in a minute");
        }
        if (windows.size() > 10_000) windows.entrySet().removeIf(e -> now - e.getValue().start() >= windowMillis);
    }
}
