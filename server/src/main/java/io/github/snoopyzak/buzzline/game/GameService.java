package io.github.snoopyzak.buzzline.game;

import io.github.snoopyzak.buzzline.config.BuzzlineProperties;
import io.github.snoopyzak.buzzline.history.HistoryService;
import io.github.snoopyzak.buzzline.quiz.Quiz;
import io.github.snoopyzak.buzzline.quiz.QuizService;
import io.github.snoopyzak.buzzline.ws.GameHub;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ScheduledFuture;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.scheduling.TaskScheduler;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.web.socket.WebSocketSession;

/**
 * Owns the live games (in memory: they are short-lived and latency-sensitive) and turns
 * host commands, player answers and timer ticks into state changes plus fresh snapshots for every screen.
 */
@Service
public class GameService {
    private static final Logger log = LoggerFactory.getLogger(GameService.class);
    private static final Set<String> REACTIONS = Set.of("🔥", "😂", "😮", "👏", "❤️", "🎉", "🤯", "👀");
    private static final Duration FINISHED_TTL = Duration.ofMinutes(20);
    private static final Duration IDLE_TTL = Duration.ofHours(3);

    private final Map<String, Game> games = new ConcurrentHashMap<>();
    private final Map<String, ScheduledFuture<?>> timers = new ConcurrentHashMap<>();
    private final Map<String, Long> lastReaction = new ConcurrentHashMap<>();
    private final SecureRandom random = new SecureRandom();

    private final QuizService quizzes;
    private final HistoryService history;
    private final GameHub hub;
    private final TaskScheduler scheduler;
    private final Clock clock;
    private final BuzzlineProperties props;

    private final Counter gamesCreated;
    private final Counter gamesFinished;
    private final Counter playersJoined;
    private final Counter correctAnswers;
    private final Counter wrongAnswers;
    private final Timer answerTime;

    public GameService(QuizService quizzes, HistoryService history, GameHub hub,
                       @Qualifier("gameTimers") TaskScheduler scheduler,
                       Clock clock, BuzzlineProperties props, MeterRegistry metrics) {
        this.quizzes = quizzes;
        this.history = history;
        this.hub = hub;
        this.scheduler = scheduler;
        this.clock = clock;
        this.props = props;
        Gauge.builder("buzzline.games.active", games, Map::size).description("Games in memory").register(metrics);
        Gauge.builder("buzzline.players.connected", hub, GameHub::connectedPlayers).register(metrics);
        Gauge.builder("buzzline.hosts.connected", hub, GameHub::connectedHosts).register(metrics);
        gamesCreated = metrics.counter("buzzline.games.created");
        gamesFinished = metrics.counter("buzzline.games.finished");
        playersJoined = metrics.counter("buzzline.players.joined");
        correctAnswers = metrics.counter("buzzline.answers", "result", "correct");
        wrongAnswers = metrics.counter("buzzline.answers", "result", "wrong");
        answerTime = Timer.builder("buzzline.answer.time").description("Time players take to answer")
                .publishPercentileHistogram().register(metrics);
    }

    public record Created(String pin, String hostKey) {}

    public record Info(String pin, String title, Game.Phase phase, int playerCount, boolean joinable) {}

    // ------------------------------------------------------------------- REST

    public Created create(UUID hostId, UUID quizId) {
        Quiz quiz = quizzes.playable(quizId, hostId);
        var specs = quiz.getQuestions().stream()
                .map(q -> new Game.Spec(q.getText(), q.getChoices(), q.getCorrectIndex(), q.getTimeLimit()))
                .toList();
        for (int attempt = 0; attempt < 50; attempt++) {
            String pin = String.valueOf(100_000 + random.nextInt(900_000));
            Game game = new Game(pin, hostId, quiz.getId(), quiz.getTitle(), specs, props.maxPlayers(), now());
            if (games.putIfAbsent(pin, game) == null) {
                gamesCreated.increment();
                log.info("Game {} created for quiz '{}'", pin, quiz.getTitle());
                return new Created(pin, game.hostKey());
            }
        }
        throw new GameException("Could not allocate a game PIN, please try again");
    }

    public Optional<Info> info(String pin) {
        return Optional.ofNullable(games.get(pin)).map(g -> new Info(g.pin(), g.title(), g.phase(),
                g.playerCount(), g.phase() != Game.Phase.FINISHED));
    }

    // ------------------------------------------------------------- WebSocket

    public void attachHost(WebSocketSession session, String pin, String hostKey) {
        Game game = require(pin);
        if (!game.hostKey().equals(hostKey)) throw new GameException("This screen is not the host of game " + pin);
        hub.attachHost(pin, session);
        hub.send(session, game.hostView(now()));
    }

    public void join(WebSocketSession session, String pin, String name) {
        Game game = require(pin);
        Player p = game.join(name, now());
        playersJoined.increment();
        hub.attachPlayer(pin, p.id(), session);
        hub.send(session, new Views.Welcome("welcome", pin, p.id(), p.secret()));
        broadcast(game);
    }

    public void rejoin(WebSocketSession session, String pin, String playerId, String secret) {
        Game game = require(pin);
        Player p = game.rejoin(playerId, secret);
        hub.attachPlayer(pin, p.id(), session);
        hub.send(session, new Views.Welcome("welcome", pin, p.id(), p.secret()));
        broadcast(game);
    }

    public void answer(WebSocketSession session, int questionIndex, int choice) {
        Game game = gameOf(session);
        String playerId = playerOf(session);
        Game.AnswerOutcome outcome = game.answer(playerId, questionIndex, choice, now());
        if (!outcome.accepted()) return;
        answerTime.record(Duration.ofMillis(outcome.elapsedMillis()));
        if (outcome.everyoneAnswered()) {
            reveal(game);
        } else {
            hub.toPlayer(game.pin(), playerId, game.playerView(playerId, now()));
            hub.toHosts(game.pin(), game.hostView(now()));
        }
    }

    public void react(WebSocketSession session, String emoji) {
        if (!REACTIONS.contains(emoji)) return;
        Game game = gameOf(session);
        String playerId = playerOf(session);
        long t = now();
        Long last = lastReaction.put(game.pin() + ":" + playerId, t);
        if (last != null && t - last < 400) return; // keep the big screen readable
        Player p = game.player(playerId);
        if (p != null) hub.toHosts(game.pin(), new Views.Reaction("reaction", emoji, p.name(), p.avatar()));
    }

    public void hostCommand(WebSocketSession session, String command, String argument) {
        if (!"host".equals(session.getAttributes().get(GameHub.ATTR_ROLE))) {
            throw new GameException("Only the host can do that");
        }
        Game game = gameOf(session);
        switch (command) {
            case "start" -> {
                game.start(now());
                scheduleReveal(game);
                broadcast(game);
            }
            case "next" -> {
                boolean newQuestion = game.next(now());
                if (newQuestion) scheduleReveal(game);
                if (game.phase() == Game.Phase.FINISHED) finished(game);
                broadcast(game);
            }
            case "skip" -> reveal(game);
            case "end" -> {
                game.end(now());
                cancelTimer(game);
                finished(game);
                broadcast(game);
            }
            case "kick" -> {
                if (argument == null) return;
                boolean everyone = game.kick(argument);
                hub.closePlayer(game.pin(), argument, new Views.Kicked("kicked", "The host removed you from the game"));
                if (everyone) reveal(game);
                else broadcast(game);
            }
            default -> throw new GameException("Unknown command");
        }
    }

    public void disconnected(WebSocketSession session) {
        String playerId = hub.detach(session);
        String pin = (String) session.getAttributes().get(GameHub.ATTR_PIN);
        if (playerId == null || pin == null) return;
        Game game = games.get(pin);
        if (game == null) return;
        boolean everyone = game.setConnected(playerId, false);
        if (everyone) reveal(game);
        else hub.toHosts(pin, game.hostView(now()));
    }

    // -------------------------------------------------------------- internals

    private void reveal(Game game) {
        if (!game.reveal(now())) return;
        cancelTimer(game);
        var view = game.hostView(now());
        if (view.reveal() != null) {
            correctAnswers.increment(view.reveal().correctCount());
            wrongAnswers.increment(Math.max(0, game.playerCount() - view.reveal().correctCount()));
        }
        broadcast(game);
    }

    private void scheduleReveal(Game game) {
        cancelTimer(game);
        int index = game.index();
        Instant at = Instant.ofEpochMilli(game.deadline() + Game.GRACE_MILLIS);
        timers.put(game.pin(), scheduler.schedule(() -> {
            try {
                if (game.phase() == Game.Phase.QUESTION && game.index() == index) reveal(game);
            } catch (RuntimeException e) {
                log.warn("Reveal timer failed for game {}", game.pin(), e);
            }
        }, at));
    }

    private void cancelTimer(Game game) {
        ScheduledFuture<?> f = timers.remove(game.pin());
        if (f != null) f.cancel(false);
    }

    private void finished(Game game) {
        gamesFinished.increment();
        try {
            history.record(game);
        } catch (RuntimeException e) {
            log.error("Could not save results of game {}", game.pin(), e);
        }
    }

    private void broadcast(Game game) {
        long t = now();
        hub.toHosts(game.pin(), game.hostView(t));
        for (String id : game.playerIds()) hub.toPlayer(game.pin(), id, game.playerView(id, t));
    }

    private Game require(String pin) {
        Game game = pin == null ? null : games.get(pin.trim());
        if (game == null) throw new GameException("No game with PIN " + pin + ". Check the number on the big screen.");
        return game;
    }

    private Game gameOf(WebSocketSession session) {
        String pin = (String) session.getAttributes().get(GameHub.ATTR_PIN);
        if (pin == null) throw new GameException("Join a game first");
        Game game = games.get(pin);
        if (game == null) throw new GameException("This game has closed");
        return game;
    }

    private static String playerOf(WebSocketSession session) {
        String id = (String) session.getAttributes().get(GameHub.ATTR_PLAYER);
        if (id == null) throw new GameException("Join a game first");
        return id;
    }

    private long now() {
        return clock.millis();
    }

    /** Drops finished and abandoned games so memory stays flat. */
    @Scheduled(fixedDelay = 60_000)
    void sweep() {
        long t = now();
        games.values().removeIf(g -> {
            boolean expired = (g.phase() == Game.Phase.FINISHED && t - g.finishedAt() > FINISHED_TTL.toMillis())
                    || t - g.lastActivity() > IDLE_TTL.toMillis();
            if (expired) {
                cancelTimer(g);
                hub.closeGame(g.pin());
                lastReaction.keySet().removeIf(k -> k.startsWith(g.pin() + ":"));
                log.info("Game {} closed", g.pin());
            }
            return expired;
        });
    }
}
