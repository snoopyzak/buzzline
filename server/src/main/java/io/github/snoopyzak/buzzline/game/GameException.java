package io.github.snoopyzak.buzzline.game;

/** A rule was broken (wrong PIN, name taken, too late…). The message is shown to the user as is. */
public class GameException extends RuntimeException {
    public GameException(String message) {
        super(message);
    }
}
