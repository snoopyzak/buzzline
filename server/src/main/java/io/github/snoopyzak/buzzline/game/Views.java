package io.github.snoopyzak.buzzline.game;

import java.util.List;

/** Everything the server sends. Each client gets a full snapshot of what it should show, so reconnects are trivial. */
public final class Views {
    private Views() {}

    public record PlayerChip(String id, String name, String avatar, boolean connected) {}

    public record QuestionView(int index, int total, String text, List<String> choices, int timeLimit, long endsAt) {}

    public record RevealView(int correctIndex, int[] counts, int correctCount, int answered) {}

    public record Standing(String id, String name, String avatar, int score, int rank, int previousRank,
                           int lastPoints, boolean lastCorrect, int streak, int correctCount) {}

    public record HostView(String type, String pin, String title, Game.Phase phase, int questionCount,
                           List<PlayerChip> players, QuestionView question, int answered, RevealView reveal,
                           List<Standing> leaderboard, long now) {}

    public record Me(String id, String name, String avatar, int score, int rank, int streak, int correctCount) {}

    public record Result(boolean answered, boolean correct, int points, int correctIndex, String correctText) {}

    public record PlayerView(String type, String pin, String title, Game.Phase phase, int questionCount, Me me,
                             int playerCount, QuestionView question, Integer myChoice, Result result,
                             List<Standing> podium, long now) {}

    public record Welcome(String type, String pin, String playerId, String secret) {}

    public record Reaction(String type, String emoji, String name, String avatar) {}

    public record Error(String type, String message) {}

    public record Kicked(String type, String message) {}

    public static Error error(String message) {
        return new Error("error", message);
    }
}
