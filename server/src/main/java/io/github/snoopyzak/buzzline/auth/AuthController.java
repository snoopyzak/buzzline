package io.github.snoopyzak.buzzline.auth;

import io.github.snoopyzak.buzzline.config.RateLimiter;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.security.SecureRandom;
import java.time.Clock;
import java.util.Locale;
import java.util.UUID;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
public class AuthController {

    public record RegisterRequest(
            @NotBlank @Email @Size(max = 120) String email,
            @NotBlank @Size(max = 40) String name,
            @NotBlank @Size(min = 8, max = 100) String password) {}

    public record LoginRequest(@NotBlank String email, @NotBlank String password) {}

    public record UserView(UUID id, String email, String name) {
        static UserView of(User u) {
            return new UserView(u.getId(), u.getEmail(), u.getDisplayName());
        }
    }

    private static final String[] DEMO_NAMES = {"Quizmaster", "Trivia Captain", "Game Show Host", "Question Wizard"};

    private final UserRepository users;
    private final PasswordEncoder passwords;
    private final Sessions sessions;
    private final RateLimiter limiter;
    private final SecureRandom random = new SecureRandom();

    public AuthController(UserRepository users, PasswordEncoder passwords, Sessions sessions, Clock clock) {
        this.users = users;
        this.passwords = passwords;
        this.sessions = sessions;
        this.limiter = new RateLimiter(20, 60_000, clock);
    }

    @PostMapping("/api/auth/register")
    @Transactional
    public ResponseEntity<UserView> register(@Valid @RequestBody RegisterRequest body, HttpServletRequest request) {
        limiter.check(request.getRemoteAddr());
        String email = body.email().trim().toLowerCase(Locale.ROOT);
        if (users.existsByEmail(email)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "That email already has an account");
        }
        User user = users.save(new User(email, body.name().trim(), passwords.encode(body.password())));
        return signedIn(HttpStatus.CREATED, user);
    }

    @PostMapping("/api/auth/login")
    public ResponseEntity<UserView> login(@Valid @RequestBody LoginRequest body, HttpServletRequest request) {
        limiter.check(request.getRemoteAddr());
        User user = users.findByEmail(body.email().trim().toLowerCase(Locale.ROOT))
                .filter(u -> passwords.matches(body.password(), u.getPasswordHash()))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Wrong email or password"));
        return signedIn(HttpStatus.OK, user);
    }

    /** One-click throwaway host account, so anyone can try hosting without signing up. */
    @PostMapping("/api/auth/demo")
    @Transactional
    public ResponseEntity<UserView> demo(HttpServletRequest request) {
        limiter.check(request.getRemoteAddr());
        String tag = Integer.toString(1000 + random.nextInt(9000));
        String name = DEMO_NAMES[random.nextInt(DEMO_NAMES.length)] + " " + tag;
        String email = "demo-" + UUID.randomUUID() + "@demo.buzzline.local";
        byte[] secret = new byte[24];
        random.nextBytes(secret);
        User user = users.save(new User(email, name, passwords.encode(java.util.HexFormat.of().formatHex(secret))));
        return signedIn(HttpStatus.CREATED, user);
    }

    @PostMapping("/api/auth/logout")
    public ResponseEntity<Void> logout() {
        return ResponseEntity.noContent().header(HttpHeaders.SET_COOKIE, sessions.clear().toString()).build();
    }

    @GetMapping("/api/me")
    public UserView me(@AuthenticationPrincipal Jwt jwt) {
        return users.findById(Sessions.userId(jwt))
                .map(UserView::of)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Please sign in first"));
    }

    private ResponseEntity<UserView> signedIn(HttpStatus status, User user) {
        return ResponseEntity.status(status)
                .header(HttpHeaders.SET_COOKIE, sessions.issue(user).toString())
                .body(UserView.of(user));
    }
}
