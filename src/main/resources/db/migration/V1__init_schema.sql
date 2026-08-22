-- ============================================================
-- V1: Initial schema for Word Play Game
-- ============================================================

CREATE EXTENSION IF NOT EXISTS "pgcrypto";

-- ---------------------------------------------------------------
-- users
-- ---------------------------------------------------------------
CREATE TABLE users (
    id             UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    username       VARCHAR(50)  NOT NULL UNIQUE,
    email          VARCHAR(255) NOT NULL UNIQUE,
    password       VARCHAR(255) NOT NULL,
    total_score    BIGINT       NOT NULL DEFAULT 0,
    created_at     TIMESTAMP    NOT NULL DEFAULT now()
);

CREATE INDEX idx_users_total_score ON users (total_score DESC);

-- ---------------------------------------------------------------
-- levels
-- ---------------------------------------------------------------
CREATE TABLE levels (
    id                BIGSERIAL PRIMARY KEY,
    level_number      INTEGER      NOT NULL UNIQUE,
    letters           VARCHAR(20)  NOT NULL,
    center_letter     VARCHAR(1),
    min_score_to_pass INTEGER      NOT NULL DEFAULT 0
);

CREATE TABLE level_target_words (
    level_id   BIGINT NOT NULL REFERENCES levels (id) ON DELETE CASCADE,
    target_word VARCHAR(30) NOT NULL
);

CREATE INDEX idx_level_target_words_level_id ON level_target_words (level_id);

-- ---------------------------------------------------------------
-- game_sessions
-- ---------------------------------------------------------------
CREATE TABLE game_sessions (
    id            UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id       UUID NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    level_id      BIGINT NOT NULL REFERENCES levels (id) ON DELETE CASCADE,
    current_score INTEGER NOT NULL DEFAULT 0,
    status        VARCHAR(20) NOT NULL DEFAULT 'IN_PROGRESS',
    started_at    TIMESTAMP NOT NULL DEFAULT now(),
    ended_at      TIMESTAMP
);

CREATE TABLE game_session_found_words (
    game_session_id UUID NOT NULL REFERENCES game_sessions (id) ON DELETE CASCADE,
    found_word      VARCHAR(30) NOT NULL
);

CREATE UNIQUE INDEX idx_session_word_unique ON game_session_found_words (game_session_id, found_word);
CREATE INDEX idx_game_sessions_user_id ON game_sessions (user_id);
CREATE INDEX idx_game_sessions_user_level_status ON game_sessions (user_id, level_id, status);

-- ---------------------------------------------------------------
-- score_history
-- ---------------------------------------------------------------
CREATE TABLE score_history (
    id           BIGSERIAL PRIMARY KEY,
    user_id      UUID NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    score        INTEGER NOT NULL,
    achieved_at  TIMESTAMP NOT NULL DEFAULT now()
);

CREATE INDEX idx_score_history_user_id ON score_history (user_id);

-- ---------------------------------------------------------------
-- Seed a couple of sample levels so the API is testable out of the box
-- ---------------------------------------------------------------
INSERT INTO levels (level_number, letters, center_letter, min_score_to_pass) VALUES
    (1, 'ALIONR', 'L', 500),
    (2, 'TESRCAP', 'R', 800);

INSERT INTO level_target_words (level_id, target_word) VALUES
    (1, 'LION'), (1, 'RAIL'), (1, 'ORAL'), (1, 'NAIL'), (1, 'ROLL'),
    (2, 'TRACE'), (2, 'CRATES'), (2, 'PASTER'), (2, 'CARPETS'), (2, 'SCRAPE');
