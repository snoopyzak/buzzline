# Buzzline

**Live quiz battles for any room.** A host puts a quiz on the big screen. Everyone joins from their phone with a six-digit PIN or a QR code, answers against the clock, and watches the leaderboard reshuffle after every question. The game ends on a podium with confetti.

![The host's lobby: PIN, QR code, players joining and live emoji reactions](docs/lobby.png)

[![CI](https://github.com/snoopyzak/buzzline/actions/workflows/ci.yml/badge.svg)](https://github.com/snoopyzak/buzzline/actions/workflows/ci.yml)
![Java 25](https://img.shields.io/badge/Java-25-orange?logo=openjdk)
![Spring Boot 4](https://img.shields.io/badge/Spring%20Boot-4.2-6DB33F?logo=springboot&logoColor=white)
![React 19](https://img.shields.io/badge/React-19-61DAFB?logo=react&logoColor=black)
![PostgreSQL](https://img.shields.io/badge/PostgreSQL-17-4169E1?logo=postgresql&logoColor=white)
![Docker](https://img.shields.io/badge/Docker-compose-2496ED?logo=docker&logoColor=white)

## Try it in one command

```bash
docker compose up --build
```

| What | Where |
| --- | --- |
| The app | http://localhost:8080 |
| Grafana dashboard | http://localhost:3000 (anonymous viewer) |
| Prometheus | http://localhost:9090 |

Then:

1. On the laptop that drives the big screen, open `http://<your-laptop-ip>:8080`. Use the LAN address, not `localhost`, so the QR code points somewhere phones can reach.
2. Click **Host sign in**, then **Try it instantly**. That creates a throwaway host account with no sign-up.
3. Press **Host** on any quiz in the library.
4. On phones on the same Wi-Fi, scan the QR code, or open the address shown and type the PIN. Pick a nickname.
5. Press **Start the game**.

## What it does

| On the big screen | On the phones |
| --- | --- |
| ![Question with countdown](docs/question.png) | ![Phone screens: lobby, answering, correct, wrong, final rank](docs/phones.png) |
| ![Answer distribution reveal](docs/reveal.png) | ![Animated leaderboard](docs/leaderboard.png) |

- **Hosting:** a lobby with a big PIN and a QR code. Players pop in as they join, and the host can remove anyone with a click.
- **Lobby reactions:** players tap emojis on their phones, and the emojis float up on the big screen.
- **Questions with a countdown,** synchronised to the server clock, so a phone with a wrong clock still sees the right time. The answer is revealed early once everyone has answered.
- **Scoring rewards speed:** up to 1000 points for an instant answer, sliding to 500 at the buzzer, plus +100 for each question of a streak (capped at +500).
- **Reveal:** a bar chart of how the room voted. **Leaderboard:** the rows slide from the old order into the new one, with rank-change arrows and points gained. **Podium:** 1st, 2nd and 3rd, plus confetti.
- **Reconnects:** if a phone locks or the Wi-Fi drops, the player rejoins with the same score. A per-player secret, kept in `sessionStorage`, proves it is the same phone.
- **Quiz editor:** 2 to 4 answers per question, a time limit from 5 to 120 seconds, and reordering. It ships with a library of four ready-made quizzes that you can host as they are or copy and edit.
- **Game history:** past games with the podium, the average accuracy and the question that stumped the most people.
- **Observability:** Micrometer metrics in a provisioned Grafana dashboard: live games, connected players, answers per minute, answer time p50/p95, accuracy, HTTP latency and JVM heap.

| | |
| --- | --- |
| ![Podium](docs/podium.png) | ![Grafana dashboard](docs/grafana.png) |
| ![Landing page](docs/landing.png) | ![Host dashboard](docs/dashboard.png) |
| ![Quiz editor](docs/editor.png) | ![Game history](docs/history.png) |

## Architecture

```
 phones ─┐                     ┌──────────── Docker Compose ─────────────────────────────┐
         │  HTTPS / WebSocket  │                                                         │
 big  ───┼────────────────────▶│  nginx ──/api, /ws──▶ Spring Boot ──▶ PostgreSQL 17    │
 screen  │                     │  (React build,        (REST, WebSocket,  (Flyway)        │
         │                     │   CSP, gzip)           game engine)                      │
         │                     │                            ▲ /actuator/prometheus        │
         │                     │                       Prometheus ──▶ Grafana            │
         │                     └─────────────────────────────────────────────────────────┘
```

**Server: Java 25, Spring Boot 4.2**

- **`game/Game`** is the state machine: `LOBBY → QUESTION → REVEAL → LEADERBOARD → … → FINISHED`. It is plain Java with no framework and no I/O. The current time is passed in, so every rule (scoring, streaks, late answers, ties, reconnects) is unit-tested without sockets or sleeps. Its methods are `synchronized` because socket threads and the reveal timer both touch a game.
- **Snapshots, not events.** After every change, each screen gets a full snapshot of what it should show: one view for the host and a personal view for each player. A reconnecting phone needs no replay logic; the next snapshot is the truth.
- **`GameService`** keeps live games in memory, because they are short-lived and latency-sensitive. It schedules the reveal for each question's deadline (plus a 400 ms grace period for network lag) on a dedicated `TaskScheduler`. That timer and an "everyone answered" event can race; `reveal()` is idempotent, so whichever comes first wins. Finished and idle games are swept every minute.
- **One WebSocket protocol for both roles.** Messages are small JSON objects. Each connection gets a thread-safe send decorator, a 4 KB frame limit and a 20 messages/second budget.
- **Auth for hosts only.** A signed HS256 JWT lives in an `httpOnly`, `SameSite=Strict` cookie, validated by Spring Security's OAuth2 resource server. Passwords are hashed with BCrypt. Login and sign-up are rate-limited per IP. The WebSocket carries no ambient credentials: the host screen proves itself with a per-game key returned when the game is created, so cross-site WebSocket hijacking has nothing to steal.
- **PostgreSQL with Flyway migrations.** JPA handles users and quizzes, where `choices` is a native `text[]`, and Hibernate validates the schema at startup. `JdbcClient` handles the history queries. The unique constraint on question positions is `DEFERRABLE`, so an edit can renumber questions in one transaction.

**Web: React 19, TypeScript, Vite, Tailwind CSS 4, Motion**

- Routes are lazy-loaded: the player screen is about 11 KB of JS on top of the shared core.
- `useGameSocket` reconnects with exponential backoff and re-sends `hello` (host attach or player rejoin) on every reconnect.
- A strict CSP is served by Nginx. Confetti runs on its own canvas without a `blob:` worker, so the CSP stays tight.

**Scaling note:** one server holds all live games, which comfortably covers classrooms and parties. To scale out, you would route by PIN (sticky sessions keyed on the game) rather than share game state, because every message in a game has to go through the same state machine anyway.

## Development

Requirements: Docker, plus Node 24 for the web dev server. Java and Maven are optional: `./mvnw-docker.sh` runs Maven inside the official image.

```bash
# database for development and tests
docker run -d --name buzz-db -e POSTGRES_USER=buzzline -e POSTGRES_PASSWORD=buzzline \
  -e POSTGRES_DB=buzzline -p 5432:5432 postgres:17-alpine

# server on :8080 (or: cd server && mvn spring-boot:run)
./mvnw-docker.sh spring-boot:run

# web on :5173, proxying /api and /ws to :8080
cd web && npm install && npm run dev
```

### Tests

```bash
DATABASE_URL=jdbc:postgresql://localhost:5432/buzzline ./mvnw-docker.sh test   # 19 server tests
cd web && npm test && npm run typecheck                                         # 13 web tests
```

- **`GameTest`:** the rules. Joining and name clashes, scoring maths, a full three-question game with streaks and ranks, late, invalid and double answers, disconnects, kicks, rejoining with the secret, ending early.
- **`ApiTest`:** the real app on a random port against PostgreSQL. Sign-up, login, logout and cookie flags; JSON validation errors; a stale cookie not blocking login; quizzes being private to their owner (404 for everyone else); copying from the library; Prometheus metrics.
- **`GameFlowTest`:** real games over real WebSockets. One host screen and several phones: a hijack attempt with the wrong key, duplicate names, reactions, auto-reveal once everyone has answered, a phone dropping and rejoining, skip, the podium, and the result appearing in history. Separate tests cover the server clock revealing on its own when time runs out, and the host kicking a player.

CI runs all of this, plus a Docker build of the whole stack, on every push.

## Configuration

Copy `.env.example` to `.env`. Before exposing Buzzline beyond your machine, set `JWT_SECRET` (at least 32 characters), set `COOKIE_SECURE=true` behind HTTPS, and change `DB_PASSWORD` and `GRAFANA_PASSWORD`.

## License

MIT
