-- =============================================================================
-- V23__post_follow_up_references.sql
-- AI 自动后续帖引用：与人工手动引用（post_references）分离，避免 14 天多次进展
-- 受人工引用 10 条上限影响，也避免普通编辑清除系统追加的后续帖引用；
-- 本表不关联 agent_follow_events，事件到期删除后自动引用仍保留。
-- =============================================================================

SET NAMES utf8mb4;

CREATE TABLE post_follow_up_references (
    id                 CHAR(26)    NOT NULL COMMENT 'ULID',
    post_id            CHAR(26)    NOT NULL COMMENT '被回填的旧帖',
    referenced_post_id CHAR(26)    NOT NULL COMMENT '系统追加的后续帖',
    created_at         DATETIME(3) NOT NULL COMMENT '追加时间（用于时间倒序）',
    PRIMARY KEY (id),
    UNIQUE KEY uk_post_follow_up_references_pair (post_id, referenced_post_id),
    KEY idx_post_follow_up_references_post (post_id, created_at),
    KEY idx_post_follow_up_references_referenced (referenced_post_id),
    CONSTRAINT fk_post_follow_up_references_post FOREIGN KEY (post_id) REFERENCES posts (id)
        ON DELETE CASCADE ON UPDATE RESTRICT,
    CONSTRAINT fk_post_follow_up_references_referenced FOREIGN KEY (referenced_post_id) REFERENCES posts (id)
        ON DELETE CASCADE ON UPDATE RESTRICT
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci
  COMMENT = 'AI 自动后续帖引用（独立于人工引用，事件删除后保留）';
