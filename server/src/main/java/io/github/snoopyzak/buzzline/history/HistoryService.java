package io.github.snoopyzak.buzzline.history;

import io.github.snoopyzak.buzzline.game.Game;
import java.sql.Array;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.support.SqlArrayValue;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Finished games, kept so hosts can look back at who won and which questions stumped people. */
@Service
public class HistoryService {

    public record PodiumEntry(int rank, String name, String avatar, int score) {}

    public record Hardest(int index, String text, double accuracy) {}

    public record GameSummary(UUID id, String quizTitle, Instant finishedAt, int playerCount, int questionCount,
                              double averageAccuracy, Hardest hardest, List<PodiumEntry> podium) {}

    private final JdbcClient jdbc;

    public HistoryService(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Transactional
    public void record(Game game) {
        List<Game.FinalStanding> standings = game.finalStandings();
        if (standings.isEmpty() || game.startedAt() == 0) return;
        UUID id = UUID.randomUUID();
        Double[] accuracy = Arrays.stream(game.accuracy()).boxed().toArray(Double[]::new);
        jdbc.sql("""
                INSERT INTO game_results (id, quiz_id, host_id, quiz_title, started_at, finished_at,
                                          question_count, question_texts, accuracy)
                VALUES (:id, (SELECT id FROM quizzes WHERE id = :quiz), :host, :title, :started, :finished,
                        :count, :texts, :accuracy)""")
                .param("id", id)
                .param("quiz", game.quizId())
                .param("host", game.hostId())
                .param("title", game.title())
                .param("started", Timestamp.from(Instant.ofEpochMilli(game.startedAt())))
                .param("finished", Timestamp.from(Instant.ofEpochMilli(game.finishedAt())))
                .param("count", game.questionTexts().size())
                .param("texts", new SqlArrayValue("text", (Object[]) game.questionTexts().toArray(String[]::new)))
                .param("accuracy", new SqlArrayValue("float8", (Object[]) accuracy))
                .update();
        for (Game.FinalStanding s : standings) {
            jdbc.sql("""
                    INSERT INTO game_result_players (result_id, rank, name, avatar, score, correct_count)
                    VALUES (:id, :rank, :name, :avatar, :score, :correct)""")
                    .param("id", id).param("rank", s.rank()).param("name", s.name())
                    .param("avatar", s.avatar()).param("score", s.score()).param("correct", s.correctCount())
                    .update();
        }
    }

    @Transactional(readOnly = true)
    public List<GameSummary> forHost(UUID hostId) {
        record Row(UUID id, String title, Instant finished, int questions, String[] texts, Double[] accuracy) {}
        List<Row> rows = jdbc.sql("""
                SELECT id, quiz_title, finished_at, question_count, question_texts, accuracy
                FROM game_results WHERE host_id = :host ORDER BY finished_at DESC LIMIT 50""")
                .param("host", hostId)
                .query((rs, n) -> new Row(rs.getObject("id", UUID.class), rs.getString("quiz_title"),
                        rs.getTimestamp("finished_at").toInstant(), rs.getInt("question_count"),
                        (String[]) array(rs.getArray("question_texts")),
                        (Double[]) array(rs.getArray("accuracy"))))
                .list();
        if (rows.isEmpty()) return List.of();

        Map<UUID, List<PodiumEntry>> podiums = new LinkedHashMap<>();
        Map<UUID, Integer> counts = new LinkedHashMap<>();
        jdbc.sql("""
                SELECT result_id, rank, name, avatar, score FROM game_result_players
                WHERE result_id IN (:ids) ORDER BY result_id, rank""")
                .param("ids", rows.stream().map(Row::id).toList())
                .query(rs -> {
                    UUID rid = rs.getObject("result_id", UUID.class);
                    counts.merge(rid, 1, Integer::sum);
                    if (rs.getInt("rank") <= 3) {
                        podiums.computeIfAbsent(rid, k -> new ArrayList<>()).add(new PodiumEntry(
                                rs.getInt("rank"), rs.getString("name"), rs.getString("avatar"), rs.getInt("score")));
                    }
                });

        return rows.stream().map(r -> {
            int hardest = 0;
            double sum = 0;
            for (int i = 0; i < r.accuracy().length; i++) {
                sum += r.accuracy()[i];
                if (r.accuracy()[i] < r.accuracy()[hardest]) hardest = i;
            }
            double average = r.accuracy().length == 0 ? 0 : sum / r.accuracy().length;
            Hardest h = r.texts().length == 0 ? null : new Hardest(hardest, r.texts()[hardest], r.accuracy()[hardest]);
            return new GameSummary(r.id(), r.title(), r.finished(), counts.getOrDefault(r.id(), 0), r.questions(),
                    average, h, podiums.getOrDefault(r.id(), List.of()));
        }).toList();
    }

    private static Object array(Array a) throws SQLException {
        return a.getArray();
    }
}
