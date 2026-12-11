ALTER TABLE membership ADD COLUMN all_shops BOOLEAN NOT NULL DEFAULT true;
ALTER TABLE membership ADD COLUMN invite_token_hash VARCHAR(64);
ALTER TABLE membership ADD COLUMN invited_by UUID REFERENCES membership(id) ON DELETE SET NULL;
ALTER TABLE membership ADD COLUMN accepted_at TIMESTAMPTZ;

CREATE UNIQUE INDEX uq_membership_invite_token ON membership(invite_token_hash) WHERE invite_token_hash IS NOT NULL;

CREATE TABLE membership_shop (
    membership_id UUID NOT NULL REFERENCES membership(id) ON DELETE CASCADE,
    shop_id       UUID NOT NULL REFERENCES shop(id) ON DELETE CASCADE,
    PRIMARY KEY (membership_id, shop_id)
);

CREATE INDEX idx_membership_shop_shop ON membership_shop(shop_id);

ALTER TABLE permission DROP CONSTRAINT IF EXISTS permission_module_check;
ALTER TABLE permission
    ADD CONSTRAINT permission_module_check
        CHECK (module IN ('product','price','ads','promotion','report','shop','task_ai','settings'));

INSERT INTO permission (membership_id, module, can_view, can_edit)
SELECT p.membership_id, extra.module, p.can_view, p.can_edit
  FROM permission p
 CROSS JOIN (VALUES ('price'), ('ads'), ('promotion'), ('report')) AS extra(module)
 WHERE p.module = 'product'
ON CONFLICT (membership_id, module) DO NOTHING;

ALTER TABLE audit_log DROP CONSTRAINT IF EXISTS audit_log_action_type_check;
ALTER TABLE audit_log
    ADD CONSTRAINT audit_log_action_type_check
        CHECK (action_type IN ('login','product','price','permission','plan','member','ai','ads','promotion','shop'));
