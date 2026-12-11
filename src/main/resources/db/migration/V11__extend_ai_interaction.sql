ALTER TABLE ai_interaction
    ADD COLUMN template          VARCHAR(20)   NOT NULL DEFAULT 'general_qa'
        CHECK (template IN ('listing_check','price_advice','ads_advice','report_explain',
                            'promo_check','content_check','general_qa')),
    ADD COLUMN screen            VARCHAR(40),
    ADD COLUMN headline          VARCHAR(200),
    ADD COLUMN answer            JSONB,
    ADD COLUMN context_snapshot  JSONB,
    ADD COLUMN confidence        VARCHAR(6)    CHECK (confidence IN ('low','medium','high')),
    ADD COLUMN prompt_version    VARCHAR(40),
    ADD COLUMN provider          VARCHAR(10),
    ADD COLUMN model             VARCHAR(60),
    ADD COLUMN prompt_tokens     INTEGER,
    ADD COLUMN completion_tokens INTEGER,
    ADD COLUMN reasoning_tokens  INTEGER,
    ADD COLUMN latency_ms        INTEGER,
    ADD COLUMN cost_usd          NUMERIC(12,6),
    ADD COLUMN attempts          INTEGER       NOT NULL DEFAULT 0,
    ADD COLUMN cached            BOOLEAN       NOT NULL DEFAULT false,
    ADD COLUMN fallback          BOOLEAN       NOT NULL DEFAULT false,
    ADD COLUMN validation_flags  JSONB         NOT NULL DEFAULT '[]',
    ADD COLUMN dismiss_reason    VARCHAR(200),
    ADD COLUMN action_at         TIMESTAMPTZ;

CREATE INDEX idx_ai_template ON ai_interaction (template, created_at DESC);
