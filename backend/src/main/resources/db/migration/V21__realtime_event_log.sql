-- =============================================================================
-- V21__realtime_event_log.sql
-- 消息断线恢复：按用户记录可补拉的事件（Zulip 风格事件游标）。
-- 事件与业务数据在同一事务写入，WebSocket 推送只是实时通道，重连后按 seq 补拉。
-- =============================================================================

SET NAMES utf8mb4;

CREATE TABLE realtime_events (
    seq        BIGINT      NOT NULL AUTO_INCREMENT COMMENT '全局递增事件游标',
    user_id    CHAR(26)    NOT NULL COMMENT '事件接收者',
    event_id   CHAR(26)    NOT NULL COMMENT '事件 ID（与 WebSocket 信封 id 一致，用于去重）',
    type       VARCHAR(32) NOT NULL COMMENT 'DM_MESSAGE / DM_READ / NOTIFICATION / FRIEND_*',
    version    INT         NOT NULL DEFAULT 1,
    ts         DATETIME(3) NOT NULL COMMENT '事件产生时间（UTC）',
    payload    JSON        NOT NULL COMMENT '事件 data 负载',
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    PRIMARY KEY (seq),
    UNIQUE KEY uk_realtime_events_user_event (user_id, event_id),
    KEY idx_realtime_events_user_seq (user_id, seq),
    KEY idx_realtime_events_created_at (created_at),
    CONSTRAINT fk_realtime_events_user FOREIGN KEY (user_id) REFERENCES users (id)
        ON DELETE CASCADE ON UPDATE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='实时事件日志（断线补拉）';
