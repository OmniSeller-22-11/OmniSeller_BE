CREATE TABLE ai_system_usage (
    id                BIGSERIAL PRIMARY KEY,
    workspace_id      UUID          NOT NULL REFERENCES workspace(id) ON DELETE CASCADE,
    purpose           VARCHAR(20)   NOT NULL,
    provider          VARCHAR(20),
    model             VARCHAR(80),
    prompt_tokens     INTEGER       NOT NULL DEFAULT 0,
    completion_tokens INTEGER       NOT NULL DEFAULT 0,
    latency_ms        INTEGER,
    cost_usd          NUMERIC(12,6) NOT NULL DEFAULT 0,
    created_at        TIMESTAMPTZ   NOT NULL DEFAULT now()
);

CREATE INDEX idx_ai_system_usage_created ON ai_system_usage(created_at);
CREATE INDEX idx_ai_interaction_created ON ai_interaction(created_at);

CREATE TABLE ai_cost_alert (
    kind       VARCHAR(12)   NOT NULL,
    period_key VARCHAR(10)   NOT NULL,
    spent_usd  NUMERIC(12,4) NOT NULL,
    sent_at    TIMESTAMPTZ   NOT NULL DEFAULT now(),
    PRIMARY KEY (kind, period_key)
);
