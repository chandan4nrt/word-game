# Word Play Game Backend

Production-oriented Spring Boot backend for a hybrid Tap + Swipe word game
(Spelling-Bee style): players build words from a set of board letters, an
optional required center letter, and score points — including a pangram bonus.

## Stack

- Java 17, Spring Boot 3.2.5
- PostgreSQL (system of record) + Flyway migrations
- Redis (hot-path session cache + global leaderboard via Sorted Sets)
- Spring Security + JWT (stateless)
- WebSocket/STOMP endpoint at `/ws` (SockJS) for future live leaderboard/multiplayer push
- In-memory Trie over a ~73k-word English dictionary for O(word length) validation

## Project layout

```
com.wordgame/
├── config/       SecurityConfig, RedisConfig, WebSocketConfig, TrieConfig
├── controller/   AuthController, GameController, LeaderboardController
├── dto/
│   ├── request/  RegisterRequest, LoginRequest, ValidateWordRequest
│   ├── response/ AuthResponse, ValidationResponse, LevelResponse, LeaderboardResponse
│   └── cache/    GameSessionCache (Redis-serializable session snapshot)
├── exception/    GlobalExceptionHandler, GameException, ResourceNotFoundException, ...
├── model/        User, Level, GameSession, ScoreHistory, SessionStatus
├── repository/   Spring Data JPA repositories
├── security/     JwtTokenProvider, JwtAuthenticationFilter, CustomUserDetailsService
├── service/      AuthService, GameService, WordValidationService, LeaderboardService
└── util/         Trie, TrieNode, ScoreCalculator
```

## Running locally

**1. Start Postgres + Redis**

```bash
docker compose up -d
```

**2. Build and run**

```bash
mvn clean package
java -jar target/wordgame-backend.jar
```

Or during development:

```bash
mvn spring-boot:run
```

> This sandbox doesn't have access to Maven Central, so the build itself was
> not run here — only the source was generated. On your machine (with normal
> internet access) `mvn clean package` will resolve all dependencies fine.

**3. Configuration**

All config lives in `application.yml` and is overridable via environment variables:

| Variable | Default | Purpose |
|---|---|---|
| `DB_URL` | `jdbc:postgresql://localhost:5432/wordgame` | Postgres connection |
| `DB_USERNAME` / `DB_PASSWORD` | `postgres` / `postgres` | Postgres credentials |
| `REDIS_HOST` / `REDIS_PORT` | `localhost` / `6379` | Redis connection |
| `JWT_SECRET` | (dev default, **change in prod**) | Must be ≥ 32 bytes for HS256 |
| `JWT_EXPIRATION_MS` | `86400000` (24h) | Token lifetime |
| `SESSION_CACHE_TTL_MINUTES` | `120` | How long an active session survives in Redis |

Flyway runs `V1__init_schema.sql` automatically on startup, creating all
tables and seeding two sample levels (`ALIONR`/center `L`, `TESRCAP`/center `R`)
so the API is testable immediately.

## API quick reference

### Auth

```bash
curl -X POST localhost:8080/api/v1/auth/register \
  -H "Content-Type: application/json" \
  -d '{"username":"alice","email":"alice@example.com","password":"password123"}'

curl -X POST localhost:8080/api/v1/auth/login \
  -H "Content-Type: application/json" \
  -d '{"username":"alice","password":"password123"}'
```

Both return `{ userId, username, token, tokenType }`. Use the token as
`Authorization: Bearer <token>` on every `/api/v1/game/**` and
`/api/v1/leaderboard/**` call.

### Start / resume a session

```bash
curl -X POST "localhost:8080/api/v1/game/session/start?levelId=1" \
  -H "Authorization: Bearer <token>"
```

### Submit a word

```bash
curl -X POST localhost:8080/api/v1/game/validate \
  -H "Authorization: Bearer <token>" \
  -H "Content-Type: application/json" \
  -d '{"sessionId":"<uuid-from-session-start>","word":"LION","timeTakenSeconds":5}'
```

### Global leaderboard

```bash
curl localhost:8080/api/v1/leaderboard/global -H "Authorization: Bearer <token>"
```

## Design notes

- **Trie**: built once at boot in `WordValidationService#loadDictionary`
  (`@PostConstruct`), reading `dictionary/words.txt` from the classpath into a
  shared `Trie` bean. Lookups are `O(word length)`.
- **Session hot path**: `GameService` keeps the authoritative *live* session
  state (found words, running score) in Redis as a `GameSessionCache` JSON
  blob, keyed `session:{sessionId}`, so every word submission avoids a
  Postgres round trip. It's flushed to Postgres immediately when a level
  completes, and a `@Scheduled` job (`GameService#scheduledFlush`, every 5
  minutes) sweeps any still-active sessions back to Postgres as a safety net
  against restarts or abandoned sessions.
- **Leaderboard**: `LeaderboardService` uses a Redis Sorted Set
  (`leaderboard:global`) so `ZREVRANGE`-style top-N queries are O(log N + M)
  without touching Postgres.
- **Scoring**: centralized as pure static logic in `util/ScoreCalculator` so
  it's trivially unit-testable in isolation from Spring/JPA/Redis.
- **Dictionary data**: `dictionary/words.txt` was generated from Ubuntu's
  `wamerican` word list (public domain), filtered to alphabetic words 3–15
  letters long and uppercased — about 73,000 entries. Swap in a larger/curated
  list at the same classpath path if you need broader or more game-appropriate
  coverage (e.g. excluding obscure proper nouns).

## Known simplifications / next steps

- `timeTakenSeconds` is accepted on `/validate` but not yet used for
  anti-cheat (e.g. rejecting implausibly fast submissions) — a natural next
  addition.
- WebSocket config (`/ws`) is wired up but no controller yet publishes to
  `/topic/leaderboard`; hook `LeaderboardService.updateScore` up to a
  `SimpMessagingTemplate` broadcast if you want live leaderboard pushes.
- `CustomUserDetailsService` grants no authorities/roles; add a `role` column
  and `GrantedAuthority` mapping if you need admin vs. player endpoints.
