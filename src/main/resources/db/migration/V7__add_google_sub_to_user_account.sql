ALTER TABLE user_account ADD COLUMN google_sub VARCHAR(64);
ALTER TABLE user_account ADD CONSTRAINT uq_user_account_google_sub UNIQUE (google_sub);
ALTER TABLE user_account ALTER COLUMN password_hash DROP NOT NULL;
