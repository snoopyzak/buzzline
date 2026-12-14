package io.github.snoopyzak.buzzline.game;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.snoopyzak.buzzline.game.Game.Phase;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class GameTest {
    private static final List<Game.Spec> QUESTIONS = List.of(
            new Game.Spec("2 + 2?", List.of("3", "4", "5"), 1, 10),
            new Game.Spec("Capital of France?", List.of("Paris", "Rome"), 0, 20),
            new Game.Spec("Largest ocean?", List.of("Atlantic", "Pacific", "Indian", "Arctic"), 1, 10));

    private Game game;
    private long now;

    @BeforeEach
    void setUp() {
        now = 1_000_000;
        game = new Game("123456", UUID.randomUUID(), UUID.randomUUID(), "Test quiz", QUESTIONS, 3, now);
    }

    @Test
    void playersJoinWithUniqueNamesAndDistinctAvatars() {
        Player ada = game.join("  Ada   Lovelace ", now);
        Player bob = game.join("Bob", now);
        assertThat(ada.name()).isEqualTo("Ada Lovelace");
        assertThat(ada.avatar()).isNotEqualTo(bob.avatar());
        assertThatThrownBy(() -> game.join("ada lovelace", now)).hasMessageContaining("already has that name");
        assertThatThrownBy(() -> game.join("   ", now)).hasMessageContaining("between 1 and 16");
        assertThatThrownBy(() -> game.join("x".repeat(17), now)).hasMessageContaining("between 1 and 16");
        game.join("Cy", now);
        assertThatThrownBy(() -> game.join("Dee", now)).hasMessageContaining("full");
    }

    @Test
    void cannotStartAnEmptyGame() {
        assertThatThrownBy(() -> game.start(now)).hasMessageContaining("at least one player");
    }

    @Test
    void fasterCorrectAnswersScoreMoreAndStreaksAddBonus() {
        assertThat(Game.points(0, 10, 1)).isEqualTo(1000);
        assertThat(Game.points(10_000, 10, 1)).isEqualTo(500);
        assertThat(Game.points(5_000, 10, 1)).isEqualTo(750);
        assertThat(Game.points(99_000, 10, 1)).isEqualTo(500); // late answers are clamped
        assertThat(Game.points(0, 10, 3)).isEqualTo(1200);
        assertThat(Game.points(0, 10, 50)).isEqualTo(1500); // streak bonus caps at +500
    }

    @Test
    void fullGameFlowWithScoringRanksAndAccuracy() {
        Player ada = game.join("Ada", now);
        Player bob = game.join("Bob", now);
        game.start(now);
        assertThat(game.phase()).isEqualTo(Phase.QUESTION);

        // Q1: Ada is right after 2 s, Bob is wrong.
        assertThat(game.answer(ada.id(), 0, 1, now + 2_000).everyoneAnswered()).isFalse();
        assertThat(game.answer(bob.id(), 0, 0, now + 3_000).everyoneAnswered()).isTrue();
        assertThat(game.reveal(now + 3_000)).isTrue();
        assertThat(game.reveal(now + 3_001)).isFalse(); // idempotent
        assertThat(ada.score()).isEqualTo(900);
        assertThat(bob.score()).isZero();
        assertThat(ada.rank()).isEqualTo(1);
        var reveal = game.hostView(now).reveal();
        assertThat(reveal.counts()).containsExactly(1, 1, 0);
        assertThat(reveal.correctIndex()).isEqualTo(1);

        var adaView = game.playerView(ada.id(), now);
        assertThat(adaView.result().correct()).isTrue();
        assertThat(adaView.result().points()).isEqualTo(900);
        assertThat(adaView.result().correctText()).isEqualTo("4");

        game.next(now += 5_000); // leaderboard
        assertThat(game.phase()).isEqualTo(Phase.LEADERBOARD);
        assertThat(game.next(now += 1_000)).isTrue(); // question 2
        assertThat(game.index()).isEqualTo(1);

        // Q2: both right; Ada is on a streak.
        game.answer(bob.id(), 1, 0, now);
        game.answer(ada.id(), 1, 0, now + 20_000);
        game.reveal(now + 20_000);
        assertThat(bob.score()).isEqualTo(1000);
        assertThat(ada.score()).isEqualTo(900 + 500 + 100);
        assertThat(ada.streak()).isEqualTo(2);

        game.next(now += 1_000);
        game.next(now += 1_000);
        // Q3: nobody answers; time runs out.
        game.reveal(now + 10_000);
        assertThat(ada.streak()).isZero();
        game.next(now += 11_000);
        assertThat(game.phase()).isEqualTo(Phase.FINISHED);

        assertThat(game.accuracy()).containsExactly(0.5, 1.0, 0.0);
        var standings = game.finalStandings();
        assertThat(standings).extracting(Game.FinalStanding::name).containsExactly("Ada", "Bob");
        assertThat(game.playerView(bob.id(), now).podium()).hasSize(2);
    }

    @Test
    void lateWrongQuestionAndDoubleAnswersAreRejected() {
        Player ada = game.join("Ada", now);
        game.join("Bob", now);
        game.start(now);
        assertThatThrownBy(() -> game.answer(ada.id(), 1, 0, now)).hasMessageContaining("Time's up");
        assertThatThrownBy(() -> game.answer(ada.id(), 0, 7, now)).hasMessageContaining("not one of the choices");
        assertThatThrownBy(() -> game.answer(ada.id(), 0, 1, now + 10_000 + Game.GRACE_MILLIS + 1))
                .hasMessageContaining("Time's up");
        assertThat(game.answer(ada.id(), 0, 1, now + 1_000).accepted()).isTrue();
        assertThat(game.answer(ada.id(), 0, 2, now + 2_000).accepted()).isFalse();
    }

    @Test
    void disconnectedPlayersDoNotHoldUpTheQuestion() {
        Player ada = game.join("Ada", now);
        Player bob = game.join("Bob", now);
        game.start(now);
        game.answer(ada.id(), 0, 1, now + 1_000);
        assertThat(game.setConnected(bob.id(), false)).isTrue(); // everyone still here has answered
    }

    @Test
    void rejoinNeedsTheSecretAndKickedPlayersAreGone() {
        Player ada = game.join("Ada", now);
        Player bob = game.join("Bob", now);
        game.setConnected(ada.id(), false);
        assertThatThrownBy(() -> game.rejoin(ada.id(), "wrong")).isInstanceOf(GameException.class);
        assertThat(game.rejoin(ada.id(), ada.secret()).id()).isEqualTo(ada.id());

        game.kick(bob.id());
        assertThat(game.playerCount()).isEqualTo(1);
        assertThatThrownBy(() -> game.rejoin(bob.id(), bob.secret())).isInstanceOf(GameException.class);
        assertThat(game.playerView(bob.id(), now)).isNull();
    }

    @Test
    void endingMidQuestionScoresItAndFinishes() {
        Player ada = game.join("Ada", now);
        game.start(now);
        game.answer(ada.id(), 0, 1, now);
        game.end(now + 100);
        assertThat(game.phase()).isEqualTo(Phase.FINISHED);
        assertThat(ada.score()).isEqualTo(1000);
        // Only the question that was played counts towards the stats.
        assertThat(game.accuracy()).containsExactly(1.0);
        assertThat(game.questionTexts()).containsExactly("2 + 2?");
        assertThatThrownBy(() -> game.join("Late", now)).hasMessageContaining("ended");
    }

    @Test
    void hostSeesNoStandingsBeforeTheFirstReveal() {
        game.join("Ada", now);
        assertThat(game.hostView(now).leaderboard()).isEmpty();
        assertThat(game.hostView(now).question()).isNull();
        game.start(now);
        assertThat(game.hostView(now).question().choices()).containsExactly("3", "4", "5");
        assertThat(game.hostView(now).question().endsAt()).isEqualTo(now + 10_000);
    }
}
