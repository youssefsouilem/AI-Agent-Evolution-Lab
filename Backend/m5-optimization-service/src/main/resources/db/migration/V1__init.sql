-- M5 : schéma initial (PostgreSQL). Les tables propres à Optuna sont créées par le moteur Python.

CREATE TABLE optimization_study (
    id                    BIGSERIAL PRIMARY KEY,
    name                  VARCHAR(255) NOT NULL,
    owner_id              VARCHAR(255) NOT NULL,
    owner_name            VARCHAR(255),
    agent_id              BIGINT       NOT NULL,
    agent_name            VARCHAR(255),
    base_version_id       BIGINT       NOT NULL,
    benchmark_id          BIGINT       NOT NULL,
    benchmark_name        VARCHAR(255),
    benchmark_version     VARCHAR(255),
    status                VARCHAR(20)  NOT NULL,
    phase                 VARCHAR(20)  NOT NULL DEFAULT 'SEARCH',
    max_trials            INT          NOT NULL,
    objective             VARCHAR(30)  NOT NULL,
    repeats_per_trial     INT          NOT NULL,
    early_stop_mode       VARCHAR(20)  NOT NULL,
    early_stop_patience   INT,
    max_duration_minutes  INT          NOT NULL,
    max_total_tokens      BIGINT,
    min_safety_score      INT          NOT NULL,
    sampler               VARCHAR(20)  NOT NULL,
    seed_value            BIGINT,
    optuna_version        VARCHAR(20),
    search_space          JSONB        NOT NULL,
    fixed_params          JSONB        NOT NULL,
    base_params           JSONB        NOT NULL,
    stop_reason           VARCHAR(50),
    failure_reason        VARCHAR(100),
    last_apply_error      VARCHAR(255),
    mlflow_experiment_id  VARCHAR(100),
    total_tokens          BIGINT       NOT NULL DEFAULT 0,
    convergence_json      TEXT,
    created_at            TIMESTAMPTZ  NOT NULL,
    started_at            TIMESTAMPTZ,
    finished_at           TIMESTAMPTZ
);
CREATE INDEX idx_study_owner  ON optimization_study (owner_id);
CREATE INDEX idx_study_status ON optimization_study (status);

CREATE TABLE optimization_trial (
    id              BIGSERIAL PRIMARY KEY,
    study_id        BIGINT      NOT NULL REFERENCES optimization_study (id) ON DELETE CASCADE,
    trial_number    INT         NOT NULL,
    params          JSONB       NOT NULL,
    raw_scores      JSONB,
    score           DOUBLE PRECISION,
    adjusted_score  DOUBLE PRECISION,
    safety_score    DOUBLE PRECISION,
    avg_tokens      DOUBLE PRECISION,
    avg_latency_ms  DOUBLE PRECISION,
    status          VARCHAR(20) NOT NULL,
    m4_run_ids      JSONB,
    created_at      TIMESTAMPTZ NOT NULL,
    UNIQUE (study_id, trial_number)
);

CREATE TABLE best_configuration (
    study_id           BIGINT PRIMARY KEY REFERENCES optimization_study (id) ON DELETE CASCADE,
    trial_number       INT     NOT NULL,
    params             JSONB   NOT NULL,
    score              DOUBLE PRECISION,
    baseline_score     DOUBLE PRECISION,
    validated_score    DOUBLE PRECISION,
    validated_std_dev  DOUBLE PRECISION,
    significant        BOOLEAN,
    safety_score       DOUBLE PRECISION,
    importance         JSONB,
    applied_to_m1      BOOLEAN NOT NULL DEFAULT FALSE,
    applied_version_id BIGINT,
    activated          BOOLEAN NOT NULL DEFAULT FALSE,
    applied_at         TIMESTAMPTZ
);

CREATE TABLE event_outbox (
    id          BIGSERIAL PRIMARY KEY,
    event_type  VARCHAR(60) NOT NULL,
    payload     JSONB       NOT NULL,
    status      VARCHAR(10) NOT NULL DEFAULT 'PENDING',
    attempts    INT         NOT NULL DEFAULT 0,
    created_at  TIMESTAMPTZ NOT NULL,
    sent_at     TIMESTAMPTZ
);
CREATE INDEX idx_outbox_status ON event_outbox (status);
