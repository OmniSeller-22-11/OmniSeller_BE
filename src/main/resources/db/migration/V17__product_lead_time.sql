ALTER TABLE product ADD COLUMN lead_time_days SMALLINT
    CHECK (lead_time_days IS NULL OR lead_time_days BETWEEN 1 AND 180);
