package io.github.snoopyzak.buzzline.quiz;

import io.github.snoopyzak.buzzline.auth.Sessions;
import io.github.snoopyzak.buzzline.quiz.QuizDtos.QuizInput;
import io.github.snoopyzak.buzzline.quiz.QuizDtos.QuizView;
import io.github.snoopyzak.buzzline.quiz.QuizDtos.Summary;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class QuizController {
    private final QuizService service;

    public QuizController(QuizService service) {
        this.service = service;
    }

    @GetMapping("/api/library")
    public List<Summary> library() {
        return service.library();
    }

    @GetMapping("/api/quizzes")
    public List<Summary> mine(@AuthenticationPrincipal Jwt jwt) {
        return service.mine(Sessions.userId(jwt));
    }

    @GetMapping("/api/quizzes/{id}")
    public QuizView get(@PathVariable UUID id, @AuthenticationPrincipal Jwt jwt) {
        return service.view(id, Sessions.userId(jwt));
    }

    @PostMapping("/api/quizzes")
    @ResponseStatus(HttpStatus.CREATED)
    public QuizView create(@Valid @RequestBody QuizInput body, @AuthenticationPrincipal Jwt jwt) {
        return service.create(Sessions.userId(jwt), body);
    }

    @PutMapping("/api/quizzes/{id}")
    public QuizView replace(@PathVariable UUID id, @Valid @RequestBody QuizInput body,
                            @AuthenticationPrincipal Jwt jwt) {
        return service.replace(id, Sessions.userId(jwt), body);
    }

    @DeleteMapping("/api/quizzes/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable UUID id, @AuthenticationPrincipal Jwt jwt) {
        service.delete(id, Sessions.userId(jwt));
    }

    @PostMapping("/api/quizzes/{id}/copy")
    @ResponseStatus(HttpStatus.CREATED)
    public QuizView copy(@PathVariable UUID id, @AuthenticationPrincipal Jwt jwt) {
        return service.copy(id, Sessions.userId(jwt));
    }
}
