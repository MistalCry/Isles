-- =============================================================================
-- V26__post_review_requests.sql
-- 下架帖自救：作者编辑被下架（HIDDEN）帖子后申请二次审核，管理员通过恢复/驳回保持下架。
-- posts.moderation_reason 存最近一次下架/驳回原因（展示给作者）；
-- post_review_requests 存每轮申请（PENDING/APPROVED/REJECTED/CANCELLED），
-- content_version 为申请时帖子版本，驳回后必须编辑（版本递增）才能再次申请。
-- 约定同 V25：ULID CHAR(26)、utf8mb4、DATETIME(3) UTC、显式命名。
-- =============================================================================

SET NAMES utf8mb4;

ALTER TABLE posts
    ADD COLUMN moderation_reason VARCHAR(500) NULL COMMENT '最近一次下架/复审驳回原因（展示给作者）',
    ADD COLUMN hidden_at DATETIME(3) NULL COMMENT '最近一次下架时间（UTC），恢复后清空';

CREATE TABLE IF NOT EXISTS post_review_requests (
    id              CHAR(26)    NOT NULL COMMENT 'ULID',
    post_id         CHAR(26)    NOT NULL COMMENT '申请复审的帖子',
    author_id       CHAR(26)    NOT NULL COMMENT '申请人（帖子作者）users.id',
    status          VARCHAR(16) NOT NULL COMMENT 'PENDING / APPROVED / REJECTED / CANCELLED',
    content_version INT         NOT NULL COMMENT '申请时 posts.content_version（驳回后须编辑递增才能再申请）',
    reject_reason   VARCHAR(500) NULL COMMENT '驳回原因（展示给作者）',
    requested_at    DATETIME(3) NOT NULL COMMENT '申请时间（UTC）',
    decided_at      DATETIME(3) NULL COMMENT '审核决定时间（UTC）',
    decided_by      CHAR(26)    NULL COMMENT '审核管理员 users.id',
    PRIMARY KEY (id),
    KEY idx_post_review_status_requested (status, requested_at),
    KEY idx_post_review_post_requested (post_id, requested_at),
    CONSTRAINT fk_post_review_post FOREIGN KEY (post_id) REFERENCES posts (id)
        ON DELETE CASCADE ON UPDATE RESTRICT,
    CONSTRAINT fk_post_review_author FOREIGN KEY (author_id) REFERENCES users (id)
        ON DELETE RESTRICT ON UPDATE RESTRICT
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '下架帖二次审核申请';
