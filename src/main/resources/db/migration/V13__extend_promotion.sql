ALTER TABLE promotion
    ADD COLUMN usage_limit           INTEGER CHECK (usage_limit > 0),
    ADD COLUMN platform_voucher_cost BIGINT  NOT NULL DEFAULT 0 CHECK (platform_voucher_cost >= 0);
