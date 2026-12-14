package io.github.snoopyzak.buzzline.game;

import io.github.snoopyzak.buzzline.game.Views.HostView;
import io.github.snoopyzak.buzzline.game.Views.Me;
import io.github.snoopyzak.buzzline.game.Views.PlayerChip;
import io.github.snoopyzak.buzzline.game.Views.PlayerView;
import io.github.snoopyzak.buzzline.game.Views.QuestionView;
import io.github.snoopyzak.buzzline.game.Views.Result;
import io.github.snoopyzak.buzzline.game.Views.RevealView;
import io.github.snoopyzak.buzzline.game.Views.Standing;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/**
 * One live game: a state machine driven by the host, the players and the clock.
 *
 * <pre>
 * LOBBY --start--> QUESTION --all answered / time up / skip--> REVEAL
 *                     ^                                          |
 *                     +--next-- LEADERBOARD <--next (more left)--+--next (last)--> FINISHED
 * </pre>
 *
 * Pure Java with no framework or I/O: callers pass the current time in, which keeps every rule unit-testable.
 * All public methods are synchronized; a game is touched by socket threads and by the reveal timer.
 */
public final class Game {

    public enum Phase { LOBBY, QUESTION, REVEAL, LEADERBOARD, FINISHED }

    public record Spec(String text, List<String> choices, int correctIndex, int timeLimitSeconds) {}

    private record Answer(int choice, long elapsedMillis) {}

    public record AnswerOutcome(boolean accepted, boolean everyoneAnswered, long elapsedMillis) {}

    public record FinalStanding(int rank, String name, String avatar, int score, int correctCount) {}

    static final long GRACE_MILLIS = 400;
    static final int MAX_NAME = 16;
    private static final String[] AVATARS = {
        "🦊", "🐼", "🐸", "🐙", "🦄", "🐯", "🐨", "🐵", "🦁", "🐧", "🐢", "🦉", "🐳", "🦖", "🐝", "🦩",
        "🐰", "🐻", "🦦", "🦔", "🐞", "🦜", "🐬", "🦋"
    };
    private static final SecureRandom RANDOM = new SecureRandom();

    private final String pin;
    private final String hostKey;
    private final UUID hostId;
    private final UUID quizId;
    private final String title;
    private final List<Spec> questions;
    private final int maxPlayers;
    private final int avatarOffset = RANDOM.nextInt(AVATARS.length);

    private final Map<String, Player> players = new LinkedHashMap<>();
    private final Map<String, Answer> answers = new HashMap<>();
    private final double[] accuracy;

    private Phase phase = Phase.LOBBY;
    private int index = -1;
    private long questionStartedAt;
    private long deadline;
    private int[] counts = new int[0];
    private long startedAt;
    private long finishedAt;
    private long lastActivity;
    private int joinedEver;
    private int revealed; // questions that were actually played and scored

    public Game(String pin, UUID hostId, UUID quizId, String title, List<Spec> questions, int maxPlayers, long now) {
        if (questions.isEmpty()) throw new GameException("This quiz has no questions");
        this.pin = pin;
        this.hostKey = UUID.randomUUID().toString();
        this.hostId = hostId;
        this.quizId = quizId;
        this.title = title;
        this.questions = List.copyOf(questions);
        this.maxPlayers = maxPlayers;
        this.accuracy = new double[questions.size()];
        this.lastActivity = now;
    }

    // ------------------------------------------------------------------ players

    public synchronized Player join(String rawName, long now) {
        if (phase == Phase.FINISHED) throw new GameException("This game has already ended");
        String name = rawName == null ? "" : rawName.strip().replaceAll("\\s+", " ");
        if (name.isEmpty() || name.codePointCount(0, name.length()) > MAX_NAME) {
            throw new GameException("Pick a name between 1 and " + MAX_NAME + " characters");
        }
        String key = name.toLowerCase(Locale.ROOT);
        if (players.values().stream().anyMatch(p -> p.name.toLowerCase(Locale.ROOT).equals(key))) {
            throw new GameException("Someone already has that name. Try another!");
        }
        if (players.size() >= maxPlayers) throw new GameException("This game is full");
        Player p = new Player(randomHex(4), randomHex(16), name, AVATARS[(avatarOffset + joinedEver++) % AVATARS.length]);
        p.rank = players.size() + 1;
        p.previousRank = p.rank;
        players.put(p.id, p);
        lastActivity = now;
        return p;
    }

    /** Reconnects a player; the secret proves it is the same phone. */
    public synchronized Player rejoin(String playerId, String secret) {
        Player p = players.get(playerId);
        if (p == null || !p.secret.equals(secret)) throw new GameException("You are no longer in this game");
        p.connected = true;
        return p;
    }

    public synchronized boolean setConnected(String playerId, boolean connected) {
        Player p = players.get(playerId);
        if (p == null) return false;
        p.connected = connected;
        return phase == Phase.QUESTION && everyoneAnswered();
    }

    public synchronized boolean kick(String playerId) {
        players.remove(playerId);
        answers.remove(playerId);
        return phase == Phase.QUESTION && everyoneAnswered();
    }

    public synchronized Player player(String playerId) {
        return players.get(playerId);
    }

    // ---------------------------------------------------------------- the flow

    public synchronized void start(long now) {
        if (phase != Phase.LOBBY) throw new GameException("The game has already started");
        if (players.isEmpty()) throw new GameException("Wait for at least one player to join");
        startedAt = now;
        beginQuestion(0, now);
    }

    /** Advances from REVEAL or LEADERBOARD. Returns true if a new question started. */
    public synchronized boolean next(long now) {
        lastActivity = now;
        switch (phase) {
            case REVEAL -> {
                if (index == questions.size() - 1) finish(now);
                else phase = Phase.LEADERBOARD;
                return false;
            }
            case LEADERBOARD -> {
                beginQuestion(index + 1, now);
                return true;
            }
            default -> throw new GameException("Nothing to move on to right now");
        }
    }

    public synchronized AnswerOutcome answer(String playerId, int questionIndex, int choice, long now) {
        Player p = players.get(playerId);
        if (p == null) throw new GameException("You are no longer in this game");
        if (phase != Phase.QUESTION || questionIndex != index || now > deadline + GRACE_MILLIS) {
            throw new GameException("Time's up!");
        }
        Spec q = questions.get(index);
        if (choice < 0 || choice >= q.choices().size()) throw new GameException("That is not one of the choices");
        if (answers.containsKey(playerId)) return new AnswerOutcome(false, false, 0);
        long elapsed = Math.max(0, now - questionStartedAt);
        answers.put(playerId, new Answer(choice, elapsed));
        lastActivity = now;
        return new AnswerOutcome(true, everyoneAnswered(), elapsed);
    }

    /** Closes the current question and scores it. Idempotent: the timer and the last answer can race here. */
    public synchronized boolean reveal(long now) {
        if (phase != Phase.QUESTION) return false;
        Spec q = questions.get(index);
        counts = new int[q.choices().size()];
        snapshotRanks();
        int correct = 0;
        for (Player p : players.values()) {
            Answer a = answers.get(p.id);
            if (a != null) counts[a.choice()]++;
            p.lastCorrect = a != null && a.choice() == q.correctIndex();
            if (p.lastCorrect) {
                p.streak++;
                p.correctCount++;
                p.lastPoints = points(a.elapsedMillis(), q.timeLimitSeconds(), p.streak);
                p.score += p.lastPoints;
                correct++;
            } else {
                p.streak = 0;
                p.lastPoints = 0;
            }
        }
        accuracy[index] = players.isEmpty() ? 0 : (double) correct / players.size();
        revealed = index + 1;
        rank();
        phase = Phase.REVEAL;
        lastActivity = now;
        return true;
    }

    public synchronized void end(long now) {
        if (phase == Phase.FINISHED) return;
        if (phase == Phase.QUESTION) reveal(now);
        finish(now);
    }

    /**
     * Faster correct answers earn more: 1000 points for an instant answer, sliding to 500 at the buzzer,
     * plus 100 per question of an ongoing streak (capped at +500).
     */
    static int points(long elapsedMillis, int timeLimitSeconds, int streak) {
        double fraction = Math.min(1.0, Math.max(0.0, elapsedMillis / (timeLimitSeconds * 1000.0)));
        int base = (int) Math.round(1000 * (1 - fraction / 2));
        return base + Math.min(Math.max(streak - 1, 0), 5) * 100;
    }

    private void beginQuestion(int i, long now) {
        index = i;
        phase = Phase.QUESTION;
        answers.clear();
        counts = new int[0];
        questionStartedAt = now;
        deadline = now + questions.get(i).timeLimitSeconds() * 1000L;
        lastActivity = now;
    }

    private void finish(long now) {
        phase = Phase.FINISHED;
        finishedAt = now;
        lastActivity = now;
    }

    private boolean everyoneAnswered() {
        boolean anyone = false;
        for (Player p : players.values()) {
            if (!p.connected) continue;
            anyone = true;
            if (!answers.containsKey(p.id)) return false;
        }
        return anyone;
    }

    private void snapshotRanks() {
        for (Player p : players.values()) p.previousRank = p.rank;
    }

    private List<Player> ranked() {
        List<Player> list = new ArrayList<>(players.values());
        list.sort(Comparator.comparingInt((Player p) -> -p.score)
                .thenComparingInt(p -> -p.correctCount)
                .thenComparing(p -> p.name.toLowerCase(Locale.ROOT)));
        return list;
    }

    private void rank() {
        List<Player> list = ranked();
        for (int i = 0; i < list.size(); i++) list.get(i).rank = i + 1;
    }

    // ------------------------------------------------------------------- views

    public synchronized HostView hostView(long now) {
        List<PlayerChip> chips = players.values().stream()
                .map(p -> new PlayerChip(p.id, p.name, p.avatar, p.connected)).toList();
        boolean showStandings = phase == Phase.REVEAL || phase == Phase.LEADERBOARD || phase == Phase.FINISHED;
        return new HostView("host", pin, title, phase, questions.size(), chips, questionView(),
                answers.size(), revealView(), showStandings ? standings(10) : List.of(), now);
    }

    public synchronized PlayerView playerView(String playerId, long now) {
        Player p = players.get(playerId);
        if (p == null) return null;
        Me me = new Me(p.id, p.name, p.avatar, p.score, p.rank, p.streak, p.correctCount);
        Answer mine = answers.get(playerId);
        Result result = null;
        if (phase == Phase.REVEAL || phase == Phase.LEADERBOARD) {
            Spec q = questions.get(index);
            result = new Result(mine != null, p.lastCorrect, p.lastPoints, q.correctIndex(),
                    q.choices().get(q.correctIndex()));
        }
        return new PlayerView("player", pin, title, phase, questions.size(), me, players.size(), questionView(),
                mine == null ? null : mine.choice(), result,
                phase == Phase.FINISHED ? standings(3) : List.of(), now);
    }

    private QuestionView questionView() {
        if (phase == Phase.LOBBY || phase == Phase.FINISHED || index < 0) return null;
        Spec q = questions.get(index);
        return new QuestionView(index, questions.size(), q.text(), q.choices(), q.timeLimitSeconds(), deadline);
    }

    private RevealView revealView() {
        if (phase != Phase.REVEAL) return null;
        Spec q = questions.get(index);
        return new RevealView(q.correctIndex(), counts.clone(), counts[q.correctIndex()], answers.size());
    }

    private List<Standing> standings(int limit) {
        return ranked().stream().limit(limit)
                .map(p -> new Standing(p.id, p.name, p.avatar, p.score, p.rank, p.previousRank, p.lastPoints,
                        p.lastCorrect, p.streak, p.correctCount))
                .toList();
    }

    public synchronized List<FinalStanding> finalStandings() {
        return ranked().stream()
                .map(p -> new FinalStanding(p.rank, p.name, p.avatar, p.score, p.correctCount)).toList();
    }

    // ----------------------------------------------------------------- getters

    public String pin() { return pin; }
    public String hostKey() { return hostKey; }
    public UUID hostId() { return hostId; }
    public UUID quizId() { return quizId; }
    public String title() { return title; }
    public synchronized Phase phase() { return phase; }
    public synchronized int index() { return index; }
    public synchronized long deadline() { return deadline; }
    public synchronized long startedAt() { return startedAt; }
    public synchronized long finishedAt() { return finishedAt; }
    public synchronized long lastActivity() { return lastActivity; }
    public synchronized int playerCount() { return players.size(); }
    public synchronized List<String> playerIds() { return List.copyOf(players.keySet()); }
    /** Texts of the questions that were played (a host can end the game early). */
    public synchronized List<String> questionTexts() {
        return questions.subList(0, revealed).stream().map(Spec::text).toList();
    }

    /** Share of players who got each played question right. */
    public synchronized double[] accuracy() { return java.util.Arrays.copyOf(accuracy, revealed); }

    private static String randomHex(int bytes) {
        byte[] b = new byte[bytes];
        RANDOM.nextBytes(b);
        return HexFormat.of().formatHex(b);
    }
}
