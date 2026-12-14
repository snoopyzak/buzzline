package io.github.snoopyzak.buzzline.game;

import io.github.snoopyzak.buzzline.auth.Sessions;
import io.github.snoopyzak.buzzline.history.HistoryService;
import io.github.snoopyzak.buzzline.history.HistoryService.GameSummary;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
public class GameController {
    public record CreateGame(@NotNull UUID quizId) {}

    private final GameService games;
    private final HistoryService history;

    public GameController(GameService games, HistoryService history) {
        this.games = games;
        this.history = history;
    }

    /** Opens a lobby. The host key in the response lets the creator's screen take control over the socket. */
    @PostMapping("/api/games")
    @ResponseStatus(HttpStatus.CREATED)
    public GameService.Created create(@Valid @RequestBody CreateGame body, @AuthenticationPrincipal Jwt jwt) {
        try {
            return games.create(Sessions.userId(jwt), body.quizId());
        } catch (GameException e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, e.getMessage());
        }
    }

    /** Lets the join screen check a PIN before asking for a nickname. */
    @GetMapping("/api/games/{pin}")
    public GameService.Info info(@PathVariable String pin) {
        return games.info(pin).orElseThrow(() ->
                new ResponseStatusException(HttpStatus.NOT_FOUND, "No game with that PIN"));
    }

    @GetMapping("/api/history")
    public List<GameSummary> history(@AuthenticationPrincipal Jwt jwt) {
        return history.forHost(Sessions.userId(jwt));
    }
}
