Here's the complete API list from the codebase (base: http://localhost:8080):
1. Auth — public, no token needed
POST /api/v1/auth/register → 201
{
  "username": "chandan",
  "email": "chandan@test.com",
  "password": "password123"
}
POST /api/v1/auth/login → 200
{
  "username": "chandan",
  "password": "password123"
}
→ Copy the token from the response for all requests below.
2. Game — requires header Authorization: Bearer <token>
POST /api/v1/game/session/start?levelId=1 → 200
- Query param levelId (no body). Returns letters + session info (sessionId).
POST /api/v1/game/validate → 200
{
  "sessionId": "<uuid-from-start-session>",
  "word": "PLAYED",
  "timeTakenSeconds": 12
}
→ Use the sessionId returned by /session/start.
3. Leaderboard — requires Bearer token
GET /api/v1/leaderboard/global → 200 (top 50 players)
Testing order
register → login → start session → validate words (repeat) → leaderboard
Two gotchas
1. No seed levels exist — only the schema migration runs, so levelId=1 will fail until you insert one:
INSERT INTO levels (level_number, letters, center_letter, min_score_to_pass)
VALUES (1, 'PLAYED', 'A', 100);
2. 401 on game/leaderboard means missing/expired Bearer token; auth endpoints are the only ones that are permitAll.
There's also a STOMP WebSocket at /ws/** (permitAll) for live leaderboards — not testable via normal HTTP requests in Postman.