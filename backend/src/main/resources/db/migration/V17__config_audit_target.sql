-- A CONFIG target is a platform_settings.setting_key (up to 100 characters), not a ULID.
ALTER TABLE platform_audit_logs MODIFY COLUMN target_id VARCHAR(100) NULL;
