ALTER TABLE ad_campaign
    ADD COLUMN external_campaign_id VARCHAR(100);

CREATE UNIQUE INDEX uq_ad_campaign_shop_external
    ON ad_campaign (shop_id, external_campaign_id)
    WHERE external_campaign_id IS NOT NULL;

ALTER TABLE ad_campaign DROP CONSTRAINT IF EXISTS ad_campaign_health_status_check;
ALTER TABLE ad_campaign
    ADD CONSTRAINT ad_campaign_health_status_check
        CHECK (health_status IN ('good','below_target','below_breakeven','no_data'));

CREATE TABLE ad_campaign_daily (
    id           UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    campaign_id  UUID        NOT NULL REFERENCES ad_campaign(id) ON DELETE CASCADE,
    stat_date    DATE        NOT NULL,
    spend        BIGINT      NOT NULL DEFAULT 0 CHECK (spend >= 0),
    gmv          BIGINT      NOT NULL DEFAULT 0 CHECK (gmv >= 0),
    orders       INTEGER     NOT NULL DEFAULT 0 CHECK (orders >= 0),
    impressions  BIGINT      CHECK (impressions >= 0),
    clicks       BIGINT      CHECK (clicks >= 0),
    source       VARCHAR(5)  NOT NULL DEFAULT 'file' CHECK (source IN ('api','file')),
    updated_at   TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT uq_ad_campaign_daily UNIQUE (campaign_id, stat_date)
);

ALTER TABLE sync_job DROP CONSTRAINT IF EXISTS sync_job_job_type_check;
ALTER TABLE sync_job
    ADD CONSTRAINT sync_job_job_type_check CHECK (job_type IN ('product','order','full','ads'));

ALTER TABLE sync_import_file DROP CONSTRAINT IF EXISTS sync_import_file_report_type_check;
ALTER TABLE sync_import_file
    ADD CONSTRAINT sync_import_file_report_type_check CHECK (report_type IN ('orders','products','ads'));

INSERT INTO ad_campaign_daily (campaign_id, stat_date, spend, gmv, orders, source)
SELECT s.campaign_id, s.stat_date, s.spend, s.gmv,
       CASE WHEN s.price > 0 THEN round(s.gmv::numeric / s.price) ELSE 0 END,
       'file'
FROM (
    SELECT c.id AS campaign_id,
           day::date AS stat_date,
           p.price,
           round(c.daily_budget * (0.85 + (abs(hashtext(c.id::text || day::date::text)) % 16) / 100.0)) AS spend,
           round(c.daily_budget * (0.85 + (abs(hashtext(c.id::text || day::date::text)) % 16) / 100.0)
                 * coalesce(c.roas_actual, 0)
                 * (0.80 + (abs(hashtext(day::date::text || c.id::text)) % 41) / 100.0)) AS gmv
    FROM ad_campaign c
    JOIN product p ON p.id = c.product_id
    CROSS JOIN generate_series(current_date - 30, current_date - 1, interval '1 day') AS day
    WHERE c.workspace_id = '10000000-0000-0000-0000-000000000001'
) s;
