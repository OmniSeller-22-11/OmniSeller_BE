-- =============================================================
-- OmniSeller Physical Schema — PostgreSQL 15+
-- 20 tables · Generated from Logical ERD v2
-- =============================================================

-- Extensions
CREATE EXTENSION IF NOT EXISTS "pgcrypto";   -- gen_random_uuid()
CREATE EXTENSION IF NOT EXISTS "pg_trgm";    -- fuzzy search sản phẩm

-- =============================================================
-- 1. workspace
-- =============================================================
CREATE TABLE workspace (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    name            VARCHAR(100) NOT NULL,
    created_at      TIMESTAMPTZ  NOT NULL DEFAULT now()
);

-- =============================================================
-- 2. plan
-- =============================================================
CREATE TABLE plan (
    id                  SMALLINT PRIMARY KEY GENERATED ALWAYS AS IDENTITY,
    code                VARCHAR(20)  NOT NULL UNIQUE,  -- standard | premium | highclass
    name                VARCHAR(50)  NOT NULL,
    price_monthly       INTEGER      NOT NULL,         -- VND, không thập phân
    max_shops           SMALLINT     NOT NULL,
    max_staff           SMALLINT     NOT NULL,         -- -1 = unlimited
    ai_quota_monthly    INTEGER      NOT NULL,
    sync_interval_min   SMALLINT     NOT NULL,
    feature_flags       JSONB        NOT NULL DEFAULT '[]'
);

-- =============================================================
-- 3. subscription  (gộp ai_quota)
-- =============================================================
CREATE TABLE subscription (
    id                      UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    workspace_id            UUID        NOT NULL REFERENCES workspace(id),
    plan_id                 SMALLINT    NOT NULL REFERENCES plan(id),
    billing_cycle           VARCHAR(10) NOT NULL CHECK (billing_cycle IN ('monthly','yearly')),
    current_period_start    DATE        NOT NULL,
    current_period_end      DATE        NOT NULL,
    status                  VARCHAR(15) NOT NULL DEFAULT 'active'
                            CHECK (status IN ('active','expired','cancelled')),
    ai_used_count           INTEGER     NOT NULL DEFAULT 0,
    ai_quota_reset_date     DATE        NOT NULL,

    CONSTRAINT uq_subscription_ws UNIQUE (workspace_id)
);

-- =============================================================
-- 4. user_account
-- =============================================================
CREATE TABLE user_account (
    id                UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    email             VARCHAR(255) NOT NULL UNIQUE,
    name              VARCHAR(100) NOT NULL,
    avatar_initials   VARCHAR(2),
    password_hash     VARCHAR(255) NOT NULL,
    last_active_at    TIMESTAMPTZ
);

-- =============================================================
-- 5. membership
-- =============================================================
CREATE TABLE membership (
    id                UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    workspace_id      UUID        NOT NULL REFERENCES workspace(id),
    user_id           UUID        NOT NULL REFERENCES user_account(id),
    role              VARCHAR(10) NOT NULL CHECK (role IN ('owner','manager','staff')),
    status            VARCHAR(10) NOT NULL DEFAULT 'invited'
                      CHECK (status IN ('active','invited')),
    invite_expires_at TIMESTAMPTZ,
    created_at        TIMESTAMPTZ NOT NULL DEFAULT now(),

    CONSTRAINT uq_membership UNIQUE (workspace_id, user_id)
);

-- =============================================================
-- 6. permission
-- =============================================================
CREATE TABLE permission (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    membership_id   UUID        NOT NULL REFERENCES membership(id) ON DELETE CASCADE,
    module          VARCHAR(15) NOT NULL
                    CHECK (module IN ('product','shop','task_ai','settings')),
    can_view        BOOLEAN     NOT NULL DEFAULT false,
    can_edit        BOOLEAN     NOT NULL DEFAULT false,

    CONSTRAINT uq_permission UNIQUE (membership_id, module)
);

-- =============================================================
-- 7. shop
-- =============================================================
CREATE TABLE shop (
    id                  UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    workspace_id        UUID         NOT NULL REFERENCES workspace(id),
    channel             VARCHAR(15)  NOT NULL
                        CHECK (channel IN ('shopee','tiktok_shop','website')),
    shop_name           VARCHAR(100) NOT NULL,
    external_shop_id    VARCHAR(50),
    connection_status   VARCHAR(20)  NOT NULL DEFAULT 'connected'
                        CHECK (connection_status IN ('connected','syncing','needs_reconnect','sync_error')),
    access_token_enc    TEXT,
    refresh_token_enc   TEXT,
    token_expires_at    TIMESTAMPTZ,
    last_synced_at      TIMESTAMPTZ,
    product_count       INTEGER      NOT NULL DEFAULT 0
);

CREATE INDEX idx_shop_workspace ON shop(workspace_id);

-- =============================================================
-- 8. sync_job
-- =============================================================
CREATE TABLE sync_job (
    id              BIGINT PRIMARY KEY GENERATED ALWAYS AS IDENTITY,
    shop_id         UUID        NOT NULL REFERENCES shop(id),
    job_type        VARCHAR(10) NOT NULL CHECK (job_type IN ('product','order','full')),
    status          VARCHAR(12) NOT NULL DEFAULT 'running'
                    CHECK (status IN ('running','completed','failed')),
    total_items     INTEGER,
    processed_items INTEGER     DEFAULT 0,
    error_message   TEXT,
    started_at      TIMESTAMPTZ NOT NULL DEFAULT now(),
    finished_at     TIMESTAMPTZ
);

CREATE INDEX idx_sync_job_shop ON sync_job(shop_id, started_at DESC);

-- =============================================================
-- 9. product
-- =============================================================
CREATE TABLE product (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    workspace_id    UUID          NOT NULL REFERENCES workspace(id),
    sku             VARCHAR(50)   NOT NULL,
    name            VARCHAR(255)  NOT NULL,
    description     TEXT,
    category_path   VARCHAR(255),
    brand           VARCHAR(100),
    images          JSONB         NOT NULL DEFAULT '[]',
    tags            JSONB         NOT NULL DEFAULT '[]',
    price           NUMERIC(12,0) NOT NULL,               -- VND không thập phân
    original_price  NUMERIC(12,0),                         -- giá gốc gạch
    cost_of_goods   NUMERIC(12,0),                         -- user nhập
    stock           INTEGER       NOT NULL DEFAULT 0,
    stock_status    VARCHAR(5)    NOT NULL DEFAULT 'safe'
                    CHECK (stock_status IN ('safe','low','out')),
    status          VARCHAR(10)   NOT NULL DEFAULT 'active'
                    CHECK (status IN ('active','paused')),
    created_at      TIMESTAMPTZ   NOT NULL DEFAULT now(),
    updated_at      TIMESTAMPTZ   NOT NULL DEFAULT now(),

    CONSTRAINT uq_product_sku UNIQUE (workspace_id, sku)
);

CREATE INDEX idx_product_workspace ON product(workspace_id, status);
CREATE INDEX idx_product_name_trgm ON product USING gin (name gin_trgm_ops);

-- =============================================================
-- 10. product_listing
-- =============================================================
CREATE TABLE product_listing (
    id                UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    product_id        UUID          NOT NULL REFERENCES product(id),
    shop_id           UUID          NOT NULL REFERENCES shop(id),
    external_item_id  VARCHAR(50),
    external_sku      VARCHAR(50),
    channel_price     NUMERIC(12,0),
    channel_stock     INTEGER,
    channel_status    VARCHAR(10)   DEFAULT 'normal'
                      CHECK (channel_status IN ('normal','banned','unlisted')),
    is_synced         BOOLEAN       NOT NULL DEFAULT false,
    last_synced_at    TIMESTAMPTZ,

    CONSTRAINT uq_product_listing UNIQUE (product_id, shop_id)
);

CREATE INDEX idx_listing_shop ON product_listing(shop_id, is_synced);
CREATE INDEX idx_listing_product ON product_listing(product_id);

-- =============================================================
-- 11. cost_profile
-- =============================================================
CREATE TABLE cost_profile (
    id                  UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    product_id          UUID         NOT NULL REFERENCES product(id),
    shop_id             UUID         NOT NULL REFERENCES shop(id),
    platform_fee_pct    NUMERIC(5,2) NOT NULL,             -- 9.50
    shipping_cost       NUMERIC(12,0) NOT NULL DEFAULT 0,
    ad_cost_per_order   NUMERIC(12,0) NOT NULL DEFAULT 0,
    net_profit          NUMERIC(12,0),                      -- computed, cached
    net_margin_pct      NUMERIC(5,2),                       -- computed, cached
    breakeven_price     NUMERIC(12,0),                      -- computed, cached
    updated_at          TIMESTAMPTZ  NOT NULL DEFAULT now(),

    CONSTRAINT uq_cost_profile UNIQUE (product_id, shop_id)
);

-- =============================================================
-- 12. order_header  (read-only, synced from channels)
-- =============================================================
CREATE TABLE order_header (
    id                  UUID         NOT NULL DEFAULT gen_random_uuid(),
    shop_id             UUID          NOT NULL,
    external_order_id   VARCHAR(50)   NOT NULL,
    status              VARCHAR(12)   NOT NULL
                        CHECK (status IN ('pending','packing','shipping','completed','cancelled')),
    item_count          SMALLINT      NOT NULL DEFAULT 1,
    total_amount        NUMERIC(12,0) NOT NULL,
    ordered_at          TIMESTAMPTZ   NOT NULL,
    synced_at           TIMESTAMPTZ   NOT NULL DEFAULT now(),

    PRIMARY KEY (id, ordered_at),
    CONSTRAINT uq_order_ext UNIQUE (shop_id, external_order_id, ordered_at)
) PARTITION BY RANGE (ordered_at);

-- Partition mẫu — tạo thêm mỗi tháng bằng cron hoặc pg_partman
CREATE TABLE order_header_2026_10 PARTITION OF order_header
    FOR VALUES FROM ('2026-10-01') TO ('2026-11-01');
CREATE TABLE order_header_2026_11 PARTITION OF order_header
    FOR VALUES FROM ('2026-11-01') TO ('2026-12-01');
CREATE TABLE order_header_default PARTITION OF order_header DEFAULT;

CREATE INDEX idx_order_shop_date ON order_header(shop_id, ordered_at DESC);

-- =============================================================
-- 13. order_line
-- =============================================================
CREATE TABLE order_line (
    id                  UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    order_id            UUID          NOT NULL,
    product_listing_id  UUID          REFERENCES product_listing(id),
    external_item_id    VARCHAR(50),
    product_name        VARCHAR(255),                      -- denorm cho hiển thị
    quantity            SMALLINT      NOT NULL DEFAULT 1,
    unit_price          NUMERIC(12,0) NOT NULL
);

CREATE INDEX idx_order_line_order ON order_line(order_id);

-- =============================================================
-- 14. ad_campaign
-- =============================================================
CREATE TABLE ad_campaign (
    id                UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    workspace_id      UUID          NOT NULL REFERENCES workspace(id),
    product_id        UUID          NOT NULL REFERENCES product(id),
    shop_id           UUID          NOT NULL REFERENCES shop(id),
    name              VARCHAR(200)  NOT NULL,
    channel_ad_type   VARCHAR(15)   NOT NULL
                      CHECK (channel_ad_type IN ('shopee_ads','tiktok_ads')),
    objective         VARCHAR(15)   NOT NULL
                      CHECK (objective IN ('conversions','traffic','awareness')),
    daily_budget      NUMERIC(12,0) NOT NULL,
    start_date        DATE          NOT NULL,
    end_date          DATE          NOT NULL,
    total_revenue     NUMERIC(14,0) DEFAULT 0,
    roas_actual       NUMERIC(6,2),
    roas_breakeven    NUMERIC(6,2),
    health_status     VARCHAR(20)   DEFAULT 'good'
                      CHECK (health_status IN ('good','below_breakeven')),
    created_at        TIMESTAMPTZ   NOT NULL DEFAULT now()
);

CREATE INDEX idx_campaign_ws ON ad_campaign(workspace_id, health_status);

-- =============================================================
-- 15. promotion
-- =============================================================
CREATE TABLE promotion (
    id                UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    workspace_id      UUID          NOT NULL REFERENCES workspace(id),
    promo_type        VARCHAR(12)   NOT NULL
                      CHECK (promo_type IN ('voucher','flash_sale','combo')),
    discount_mode     VARCHAR(10)   NOT NULL
                      CHECK (discount_mode IN ('percent','fixed')),
    discount_value    NUMERIC(10,2) NOT NULL,
    max_discount      NUMERIC(12,0),
    min_order_value   NUMERIC(12,0),
    starts_at         TIMESTAMPTZ   NOT NULL,
    ends_at           TIMESTAMPTZ   NOT NULL,
    applied_shop_ids  JSONB         NOT NULL DEFAULT '[]',
    status            VARCHAR(10)   NOT NULL DEFAULT 'draft'
                      CHECK (status IN ('draft','active','ended')),
    created_at        TIMESTAMPTZ   NOT NULL DEFAULT now()
);

-- =============================================================
-- 16. promotion_product
-- =============================================================
CREATE TABLE promotion_product (
    promotion_id    UUID          NOT NULL REFERENCES promotion(id) ON DELETE CASCADE,
    product_id      UUID          NOT NULL REFERENCES product(id),
    profit_before   NUMERIC(12,0),
    profit_after    NUMERIC(12,0),
    impact_label    VARCHAR(5)    CHECK (impact_label IN ('loss','low','good')),

    PRIMARY KEY (promotion_id, product_id)
);

-- =============================================================
-- 17. rule_pack
-- =============================================================
CREATE TABLE rule_pack (
    id              SMALLINT PRIMARY KEY GENERATED ALWAYS AS IDENTITY,
    channel         VARCHAR(15) NOT NULL CHECK (channel IN ('shopee','tiktok_shop')),
    version_date    DATE        NOT NULL,
    rules           JSONB       NOT NULL DEFAULT '{}'
);

-- =============================================================
-- 18. content_check  (gộp content_violation — 5 tiêu chí cố định)
-- =============================================================
CREATE TABLE content_check (
    id                      UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    product_listing_id      UUID     NOT NULL REFERENCES product_listing(id),
    rule_pack_id            SMALLINT NOT NULL REFERENCES rule_pack(id),
    score                   SMALLINT NOT NULL,                  -- 0–5
    max_score               SMALLINT NOT NULL DEFAULT 5,
    banned_words_result     VARCHAR(8) NOT NULL CHECK (banned_words_result IN ('pass','fail','warning')),
    banned_words_detail     JSONB,                               -- {flagged, reason, suggestion}
    title_length_result     VARCHAR(8) NOT NULL CHECK (title_length_result IN ('pass','fail')),
    seo_keywords_result     VARCHAR(8) NOT NULL CHECK (seo_keywords_result IN ('pass','fail','warning')),
    seo_keywords_detail     JSONB,                               -- {missing: [...]}
    listing_rules_result    VARCHAR(8) NOT NULL CHECK (listing_rules_result IN ('pass','fail')),
    formatting_result       VARCHAR(8) NOT NULL CHECK (formatting_result IN ('pass','fail')),
    checked_at              TIMESTAMPTZ NOT NULL DEFAULT now()
);

-- =============================================================
-- 19. ai_interaction
-- =============================================================
CREATE TABLE ai_interaction (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    membership_id   UUID         NOT NULL REFERENCES membership(id),
    product_id      UUID         REFERENCES product(id),
    shop_id         UUID         REFERENCES shop(id),
    context_label   VARCHAR(200),                           -- "Bình giữ nhiệt 900ml • Shopee • 22.11 Official"
    selected_text   TEXT         NOT NULL,
    user_question   TEXT         NOT NULL,
    verdict         VARCHAR(20)  CHECK (verdict IN ('ok','needs_improvement','risky')),
    risk_level      VARCHAR(8)   CHECK (risk_level IN ('low','medium','high')),
    ai_reason       TEXT,
    ai_suggestion   TEXT,
    user_action     VARCHAR(12)  CHECK (user_action IN ('applied','copied','dismissed')),
    created_at      TIMESTAMPTZ  NOT NULL DEFAULT now()
);

CREATE INDEX idx_ai_member ON ai_interaction(membership_id, created_at DESC);

-- =============================================================
-- 20. ai_reminder
-- =============================================================
CREATE TABLE ai_reminder (
    id                  UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    workspace_id        UUID         NOT NULL REFERENCES workspace(id),
    reminder_type       VARCHAR(25)  NOT NULL
                        CHECK (reminder_type IN ('ads_below_breakeven','stock_low','missing_keywords')),
    severity            VARCHAR(10)  NOT NULL
                        CHECK (severity IN ('critical','warning','info')),
    target_product_id   UUID         REFERENCES product(id),
    title               VARCHAR(200) NOT NULL,
    subtitle            VARCHAR(300),
    action_label        VARCHAR(50),                         -- "Xử lý" | "Kiểm tra kho" | "Tối ưu"
    status              VARCHAR(12)  NOT NULL DEFAULT 'open'
                        CHECK (status IN ('open','dismissed','resolved')),
    created_at          TIMESTAMPTZ  NOT NULL DEFAULT now(),
    resolved_at         TIMESTAMPTZ
);

CREATE INDEX idx_reminder_ws ON ai_reminder(workspace_id, status, created_at DESC);

-- =============================================================
-- 21. audit_log  (append-only)
-- =============================================================
CREATE TABLE audit_log (
    id              BIGINT       NOT NULL GENERATED ALWAYS AS IDENTITY,
    workspace_id    UUID         NOT NULL,
    membership_id   UUID         NOT NULL,
    action_type     VARCHAR(15)  NOT NULL
                    CHECK (action_type IN ('login','product','price','permission','plan')),
    shop_id         UUID,
    description     VARCHAR(500) NOT NULL,
    before_value    JSONB,
    after_value     JSONB,
    ip_address      VARCHAR(45),
    created_at      TIMESTAMPTZ  NOT NULL DEFAULT now(),

    PRIMARY KEY (id, created_at)
) PARTITION BY RANGE (created_at);

CREATE TABLE audit_log_2026_10 PARTITION OF audit_log
    FOR VALUES FROM ('2026-10-01') TO ('2026-11-01');
CREATE TABLE audit_log_2026_11 PARTITION OF audit_log
    FOR VALUES FROM ('2026-11-01') TO ('2026-12-01');
CREATE TABLE audit_log_default PARTITION OF audit_log DEFAULT;

CREATE INDEX idx_audit_ws_date ON audit_log(workspace_id, created_at DESC);

-- =============================================================
-- 22. change_request
-- =============================================================
CREATE TABLE change_request (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    workspace_id    UUID         NOT NULL REFERENCES workspace(id),
    membership_id   UUID         NOT NULL REFERENCES membership(id),
    target_type     VARCHAR(20)  NOT NULL
                    CHECK (target_type IN ('product_listing','ad_campaign','promotion')),
    target_id       UUID         NOT NULL,
    field_changed   VARCHAR(50)  NOT NULL,
    before_value    TEXT,
    after_value     TEXT,
    status          VARCHAR(12)  NOT NULL DEFAULT 'pending'
                    CHECK (status IN ('pending','confirmed','applied','failed','reverted')),
    created_at      TIMESTAMPTZ  NOT NULL DEFAULT now(),
    confirmed_at    TIMESTAMPTZ
);

CREATE INDEX idx_cr_ws ON change_request(workspace_id, status, created_at DESC);

-- =============================================================
-- SEED DATA — 3 gói dịch vụ
-- =============================================================
INSERT INTO plan (code, name, price_monthly, max_shops, max_staff, ai_quota_monthly, sync_interval_min, feature_flags) VALUES
('standard',  'Standard',  299000,  2, 1,   50, 60, '["product"]'),
('premium',   'Premium',   699000,  5, 3,  300, 15, '["product","content_check","pricing","report"]'),
('highclass', 'Highclass', 1499000, 10, -1, 1000, 15, '["product","content_check","pricing","report","ads","promotion"]');

-- =============================================================
-- FUNCTION: tự động cập nhật updated_at
-- =============================================================
CREATE OR REPLACE FUNCTION trg_set_updated_at()
RETURNS TRIGGER AS $$
BEGIN
    NEW.updated_at = now();
    RETURN NEW;
END;
$$ LANGUAGE plpgsql;

CREATE TRIGGER trg_product_updated
    BEFORE UPDATE ON product
    FOR EACH ROW EXECUTE FUNCTION trg_set_updated_at();

CREATE TRIGGER trg_cost_profile_updated
    BEFORE UPDATE ON cost_profile
    FOR EACH ROW EXECUTE FUNCTION trg_set_updated_at();

-- =============================================================
-- 23. refresh_token  (quản lý phiên đăng nhập user)
-- =============================================================
-- Access token: stateless JWT, TTL 15 phút, chứa (user_id, workspace_id, role)
-- Refresh token: lưu DB, TTL 30 ngày, dùng để lấy access token mới
-- Đăng xuất = xoá row. Thu hồi quyền = xoá tất cả row của user đó.
-- Mỗi thiết bị/trình duyệt = 1 row riêng.
CREATE TABLE refresh_token (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id         UUID         NOT NULL REFERENCES user_account(id) ON DELETE CASCADE,
    workspace_id    UUID         NOT NULL REFERENCES workspace(id),
    token_hash      VARCHAR(64)  NOT NULL UNIQUE,          -- SHA-256 hash, KHÔNG lưu token thô
    device_info     VARCHAR(200),                           -- "Chrome 118 / Windows" — ghi nhận, không kiểm soát
    ip_address      VARCHAR(45),                            -- IP lúc tạo token
    expires_at      TIMESTAMPTZ  NOT NULL,                  -- now() + 30 ngày
    created_at      TIMESTAMPTZ  NOT NULL DEFAULT now()
);

CREATE INDEX idx_rt_user ON refresh_token(user_id);
CREATE INDEX idx_rt_expires ON refresh_token(expires_at);
