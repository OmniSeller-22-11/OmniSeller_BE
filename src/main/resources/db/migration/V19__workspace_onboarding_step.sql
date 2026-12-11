ALTER TABLE workspace ADD COLUMN onboarding_step VARCHAR(12)
    CHECK (onboarding_step IS NULL OR onboarding_step IN ('plan', 'connect', 'health', 'done'));
