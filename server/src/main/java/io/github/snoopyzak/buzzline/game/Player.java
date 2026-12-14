package io.github.snoopyzak.buzzline.game;

public final class Player {
    final String id;
    final String secret;
    final String name;
    final String avatar;
    int score;
    int streak;
    int correctCount;
    int lastPoints;
    boolean lastCorrect;
    int rank;
    int previousRank;
    boolean connected = true;

    Player(String id, String secret, String name, String avatar) {
        this.id = id;
        this.secret = secret;
        this.name = name;
        this.avatar = avatar;
    }

    public String id() { return id; }
    public String secret() { return secret; }
    public String name() { return name; }
    public String avatar() { return avatar; }
    public int score() { return score; }
    public int streak() { return streak; }
    public int rank() { return rank; }
}
