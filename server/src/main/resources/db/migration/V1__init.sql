CREATE TABLE users (
    id            UUID PRIMARY KEY,
    email         TEXT        NOT NULL UNIQUE,
    display_name  TEXT        NOT NULL,
    password_hash TEXT        NOT NULL,
    created_at    TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE quizzes (
    id          UUID PRIMARY KEY,
    owner_id    UUID REFERENCES users (id) ON DELETE CASCADE, -- NULL for the built-in library
    title       TEXT        NOT NULL,
    description TEXT        NOT NULL DEFAULT '',
    emoji       TEXT        NOT NULL DEFAULT '🎯',
    is_public   BOOLEAN     NOT NULL DEFAULT FALSE,
    created_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at  TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX quizzes_owner_idx ON quizzes (owner_id);

CREATE TABLE questions (
    id            UUID PRIMARY KEY,
    quiz_id       UUID    NOT NULL REFERENCES quizzes (id) ON DELETE CASCADE,
    position      INT     NOT NULL,
    text          TEXT    NOT NULL,
    choices       TEXT[]  NOT NULL,
    correct_index INT     NOT NULL,
    time_limit    INT     NOT NULL DEFAULT 20,
    CHECK (cardinality(choices) BETWEEN 2 AND 4),
    CHECK (correct_index >= 0 AND correct_index < cardinality(choices)),
    CHECK (time_limit BETWEEN 5 AND 120),
    UNIQUE (quiz_id, position) DEFERRABLE INITIALLY DEFERRED -- lets an edit renumber questions
);

-- One row per finished game, for the host's history page.
CREATE TABLE game_results (
    id             UUID PRIMARY KEY,
    quiz_id        UUID REFERENCES quizzes (id) ON DELETE SET NULL,
    host_id        UUID        NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    quiz_title     TEXT        NOT NULL,
    started_at     TIMESTAMPTZ NOT NULL,
    finished_at    TIMESTAMPTZ NOT NULL,
    question_count INT         NOT NULL,
    question_texts TEXT[]      NOT NULL,
    accuracy       DOUBLE PRECISION[] NOT NULL -- share of players who got each question right
);
CREATE INDEX game_results_host_idx ON game_results (host_id, finished_at DESC);

CREATE TABLE game_result_players (
    result_id     UUID NOT NULL REFERENCES game_results (id) ON DELETE CASCADE,
    rank          INT  NOT NULL,
    name          TEXT NOT NULL,
    avatar        TEXT NOT NULL,
    score         INT  NOT NULL,
    correct_count INT  NOT NULL,
    PRIMARY KEY (result_id, rank, name)
);
