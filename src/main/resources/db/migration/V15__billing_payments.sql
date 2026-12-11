INSERT INTO plan (code, name, price_monthly, max_shops, max_staff, ai_quota_monthly, sync_interval_min, feature_flags)
VALUES ('free', 'Free', 0, 1, 0, 10, 1440, '["product","workspace","ai"]')
ON CONFLICT (code) DO NOTHING;

UPDATE plan
   SET feature_flags = feature_flags || '["workspace","ai"]'::jsonb
 WHERE code <> 'free'
   AND NOT feature_flags @> '["workspace"]'::jsonb;

ALTER TABLE subscription DROP CONSTRAINT IF EXISTS subscription_status_check;
ALTER TABLE subscription
    ADD CONSTRAINT subscription_status_check
        CHECK (status IN ('trialing','active','past_due','expired','cancelled'));

ALTER TABLE subscription ADD COLUMN pending_plan_id SMALLINT REFERENCES plan(id);
ALTER TABLE subscription ADD COLUMN pending_billing_cycle VARCHAR(10)
    CHECK (pending_billing_cycle IN ('monthly','yearly'));
ALTER TABLE subscription ADD COLUMN grace_until DATE;

CREATE INDEX idx_subscription_lifecycle ON subscription(status, current_period_end);

CREATE SEQUENCE payment_order_code_seq START WITH 100001;

CREATE TABLE payment_order (
    id                  UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    workspace_id        UUID         NOT NULL REFERENCES workspace(id),
    plan_id             SMALLINT     NOT NULL REFERENCES plan(id),
    billing_cycle       VARCHAR(10)  NOT NULL CHECK (billing_cycle IN ('monthly','yearly')),
    amount              BIGINT       NOT NULL CHECK (amount > 0),
    credit              BIGINT       NOT NULL DEFAULT 0,
    bonus_days          INTEGER      NOT NULL DEFAULT 0,
    order_code          BIGINT       NOT NULL UNIQUE,
    provider            VARCHAR(20)  NOT NULL,
    provider_link_id    VARCHAR(64),
    checkout_url        TEXT,
    status              VARCHAR(15)  NOT NULL DEFAULT 'pending'
                        CHECK (status IN ('pending','paid','cancelled','expired','failed')),
    provider_reference  VARCHAR(64),
    created_by          UUID         REFERENCES membership(id) ON DELETE SET NULL,
    created_at          TIMESTAMPTZ  NOT NULL DEFAULT now(),
    expires_at          TIMESTAMPTZ  NOT NULL,
    paid_at             TIMESTAMPTZ
);

CREATE INDEX idx_payment_order_ws ON payment_order(workspace_id, created_at DESC);
CREATE INDEX idx_payment_order_pending ON payment_order(expires_at) WHERE status = 'pending';

UPDATE subscription
   SET current_period_start = CURRENT_DATE,
       current_period_end = CURRENT_DATE + 30
 WHERE status = 'active'
   AND current_period_end <= CURRENT_DATE;
