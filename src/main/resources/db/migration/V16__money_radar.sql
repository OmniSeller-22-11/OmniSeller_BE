ALTER TABLE ai_reminder DROP CONSTRAINT IF EXISTS ai_reminder_reminder_type_check;
ALTER TABLE ai_reminder
    ADD CONSTRAINT ai_reminder_reminder_type_check
        CHECK (reminder_type IN ('ads_below_breakeven','stock_low','missing_keywords','price_below_breakeven',
                                 'promotion_negative_margin','listing_violation','shop_sync'));

ALTER TABLE ai_reminder DROP CONSTRAINT IF EXISTS ai_reminder_status_check;
ALTER TABLE ai_reminder
    ADD CONSTRAINT ai_reminder_status_check
        CHECK (status IN ('open','snoozed','dismissed','resolved'));

ALTER TABLE ai_reminder ADD COLUMN shop_id UUID REFERENCES shop(id) ON DELETE CASCADE;
ALTER TABLE ai_reminder ADD COLUMN target_key VARCHAR(80);
ALTER TABLE ai_reminder ADD COLUMN impact_weekly BIGINT;
ALTER TABLE ai_reminder ADD COLUMN confidence NUMERIC(4,2);
ALTER TABLE ai_reminder ADD COLUMN score BIGINT;
ALTER TABLE ai_reminder ADD COLUMN impact_basis VARCHAR(400);
ALTER TABLE ai_reminder ADD COLUMN suggestion VARCHAR(300);
ALTER TABLE ai_reminder ADD COLUMN action_path VARCHAR(200);
ALTER TABLE ai_reminder ADD COLUMN signals JSONB NOT NULL DEFAULT '[]';
ALTER TABLE ai_reminder ADD COLUMN snoozed_until TIMESTAMPTZ;
ALTER TABLE ai_reminder ADD COLUMN last_seen_at TIMESTAMPTZ;
ALTER TABLE ai_reminder ADD COLUMN cleared_at TIMESTAMPTZ;

UPDATE ai_reminder
   SET status = 'resolved', resolved_at = now(), cleared_at = now()
 WHERE status = 'open' AND target_key IS NULL;

CREATE INDEX idx_reminder_target ON ai_reminder(workspace_id, target_key, created_at DESC);
CREATE UNIQUE INDEX uq_reminder_live_target ON ai_reminder(workspace_id, target_key)
    WHERE status IN ('open','snoozed') AND target_key IS NOT NULL;
CREATE INDEX idx_reminder_score ON ai_reminder(workspace_id, status, score DESC);
