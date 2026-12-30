ALTER TABLE dm_conversations
    ADD COLUMN muted_low TINYINT(1) NOT NULL DEFAULT 0 COMMENT 'user_low_id 侧免打扰' AFTER unread_high,
    ADD COLUMN muted_high TINYINT(1) NOT NULL DEFAULT 0 COMMENT 'user_high_id 侧免打扰' AFTER muted_low;
