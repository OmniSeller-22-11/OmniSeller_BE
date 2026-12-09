ALTER TABLE sync_job DROP CONSTRAINT IF EXISTS sync_job_status_check;

UPDATE sync_job
SET status = 'failed',
    finished_at = now(),
    error_message = 'Dừng khi chuyển sang engine đồng bộ mới'
WHERE status = 'running';

UPDATE shop SET connection_status = 'connected' WHERE connection_status = 'syncing';

ALTER TABLE sync_job
    ADD CONSTRAINT sync_job_status_check
        CHECK (status IN ('queued','running','retrying','completed','failed')),
    ALTER COLUMN status SET DEFAULT 'queued',
    ALTER COLUMN started_at DROP NOT NULL,
    ALTER COLUMN started_at DROP DEFAULT,
    ADD COLUMN source        VARCHAR(5)  NOT NULL DEFAULT 'api' CHECK (source IN ('api','file')),
    ADD COLUMN attempts      INTEGER     NOT NULL DEFAULT 0,
    ADD COLUMN failed_items  INTEGER     NOT NULL DEFAULT 0,
    ADD COLUMN error_details JSONB       NOT NULL DEFAULT '[]',
    ADD COLUMN queued_at     TIMESTAMPTZ NOT NULL DEFAULT now(),
    ADD COLUMN next_run_at   TIMESTAMPTZ NOT NULL DEFAULT now(),
    ADD COLUMN heartbeat_at  TIMESTAMPTZ;

UPDATE sync_job SET queued_at = started_at WHERE started_at IS NOT NULL;

CREATE UNIQUE INDEX uq_sync_job_running_shop ON sync_job (shop_id) WHERE status = 'running';
CREATE INDEX idx_sync_job_due ON sync_job (next_run_at) WHERE status IN ('queued','retrying');
CREATE INDEX idx_sync_job_heartbeat ON sync_job (heartbeat_at) WHERE status = 'running';

CREATE TABLE sync_import_file (
    id            BIGINT PRIMARY KEY GENERATED ALWAYS AS IDENTITY,
    job_id        BIGINT       NOT NULL UNIQUE REFERENCES sync_job(id) ON DELETE CASCADE,
    report_type   VARCHAR(10)  NOT NULL CHECK (report_type IN ('orders','products')),
    filename      VARCHAR(255) NOT NULL,
    content_type  VARCHAR(100),
    size_bytes    INTEGER      NOT NULL,
    data          BYTEA        NOT NULL,
    created_at    TIMESTAMPTZ  NOT NULL DEFAULT now()
);

CREATE INDEX idx_listing_shop_external_sku ON product_listing (shop_id, external_sku);
CREATE INDEX idx_listing_shop_external_item ON product_listing (shop_id, external_item_id);
