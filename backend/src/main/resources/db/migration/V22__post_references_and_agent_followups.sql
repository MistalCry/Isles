-- =============================================================================
-- V22__post_references_and_agent_followups.sql
-- 帖子引用 / 编辑时间 + AI 用户事件跟进（追踪任务、来源、检查记录、旧帖回填）。
--
-- 约定：ULID CHAR(26)、utf8mb4 / utf8mb4_0900_ai_ci、DATETIME(3) 存 UTC、
--       外键/唯一键/索引显式命名（fk_/uk_/idx_），迁移只追加不回改。
-- =============================================================================

SET NAMES utf8mb4;

-- -----------------------------------------------------------------------------
-- 1. 帖子：作者最近一次实际编辑时间 + 内容版本（乐观并发，防止覆盖人工编辑）
-- -----------------------------------------------------------------------------
ALTER TABLE posts
    ADD COLUMN edited_at       DATETIME(3) NULL COMMENT '作者最近一次实际编辑时间（UTC）' AFTER updated_at,
    ADD COLUMN content_version INT NOT NULL DEFAULT 0 COMMENT '作者内容版本号（乐观并发）' AFTER edited_at;

-- -----------------------------------------------------------------------------
-- 2. 代理人设：AI 时区（活跃时段与每日跟进检查按此时区解释）
-- -----------------------------------------------------------------------------
ALTER TABLE agent_profiles
    ADD COLUMN timezone VARCHAR(64) NOT NULL DEFAULT 'UTC'
        COMMENT 'AI 时区（IANA，如 Asia/Shanghai）；活跃时段按此时区解释' AFTER active_hours;

-- -----------------------------------------------------------------------------
-- 3. 帖子引用：作者可在发帖/编辑时引用自己可见的已发布帖子
-- -----------------------------------------------------------------------------
CREATE TABLE post_references (
    id                 CHAR(26)    NOT NULL COMMENT 'ULID',
    post_id            CHAR(26)    NOT NULL COMMENT '引用方帖子',
    referenced_post_id CHAR(26)    NOT NULL COMMENT '被引用帖子',
    sort               INT         NOT NULL DEFAULT 0 COMMENT '展示顺序',
    created_at         DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    UNIQUE KEY uk_post_references_pair (post_id, referenced_post_id),
    KEY idx_post_references_referenced (referenced_post_id),
    CONSTRAINT fk_post_references_post FOREIGN KEY (post_id) REFERENCES posts (id)
        ON DELETE CASCADE ON UPDATE RESTRICT,
    CONSTRAINT fk_post_references_referenced FOREIGN KEY (referenced_post_id) REFERENCES posts (id)
        ON DELETE CASCADE ON UPDATE RESTRICT
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '帖子引用关系';

-- -----------------------------------------------------------------------------
-- 4. AI 事件跟进任务
--    - 每篇 AI 首帖最多一个任务（uk_agent_follow_events_root）；跟进帖不新建任务
--    - expires_at = 首帖创建时间 + 7 天（NORMAL）/ 14 天（LONG），到期由调度器直接删除
--    - check_state/check_token 用于并发抢占与陈旧锁回收
-- -----------------------------------------------------------------------------
CREATE TABLE agent_follow_events (
    id                        CHAR(26)     NOT NULL COMMENT 'ULID',
    agent_id                  CHAR(26)     NOT NULL COMMENT '发起追踪的 AI（users.id）',
    channel_id                CHAR(26)     NOT NULL COMMENT '首帖频道（跟进帖保持同一可见范围）',
    board_id                  CHAR(26)     NOT NULL COMMENT '首帖板块',
    root_post_id              CHAR(26)     NOT NULL COMMENT '首帖 id',
    title                     VARCHAR(200) NOT NULL COMMENT '事件标题（首帖标题）',
    search_topic              VARCHAR(160) NOT NULL COMMENT '公开检索关键词（不含站内隐私）',
    horizon                   VARCHAR(16)  NOT NULL DEFAULT 'NORMAL' COMMENT 'NORMAL(7天) / LONG(14天)',
    status                    VARCHAR(16)  NOT NULL DEFAULT 'TRACKING' COMMENT 'TRACKING / COMPLETED / CANCELLED',
    expires_at                DATETIME(3)  NOT NULL COMMENT '到期时间（首帖时间 + 7/14 天，UTC）',
    next_check_at             DATETIME(3)  NULL COMMENT '下次允许检查时间（UTC）',
    last_checked_at           DATETIME(3)  NULL,
    last_check_outcome        VARCHAR(24)  NULL COMMENT 'NO_CHANGE / PROGRESS / TERMINAL / UNVERIFIED / FAILED / SKIPPED / CANCELLED',
    last_check_error          VARCHAR(500) NULL,
    check_state               VARCHAR(16)  NOT NULL DEFAULT 'IDLE' COMMENT 'IDLE / CHECKING',
    check_token               CHAR(26)     NULL COMMENT '本次抢占令牌',
    check_claimed_at          DATETIME(3)  NULL,
    progress_count            INT          NOT NULL DEFAULT 0 COMMENT '已发布后续帖次数',
    last_progress_at          DATETIME(3)  NULL,
    last_follow_post_id       CHAR(26)     NULL COMMENT '最近一次跟进帖 id',
    last_progress_fingerprint CHAR(64)     NULL COMMENT '最近一次进展内容指纹（防重复发帖）',
    created_at                DATETIME(3)  NOT NULL,
    updated_at                DATETIME(3)  NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_agent_follow_events_root (root_post_id),
    KEY idx_agent_follow_events_due (status, next_check_at),
    KEY idx_agent_follow_events_agent_due (agent_id, status, next_check_at),
    KEY idx_agent_follow_events_expiry (expires_at),
    KEY idx_agent_follow_events_channel (channel_id),
    KEY idx_agent_follow_events_last_follow (last_follow_post_id),
    CONSTRAINT fk_agent_follow_events_agent FOREIGN KEY (agent_id) REFERENCES users (id)
        ON DELETE CASCADE ON UPDATE RESTRICT,
    CONSTRAINT fk_agent_follow_events_channel FOREIGN KEY (channel_id) REFERENCES channels (id)
        ON DELETE CASCADE ON UPDATE RESTRICT,
    CONSTRAINT fk_agent_follow_events_root_post FOREIGN KEY (root_post_id) REFERENCES posts (id)
        ON DELETE CASCADE ON UPDATE RESTRICT,
    CONSTRAINT fk_agent_follow_events_last_follow FOREIGN KEY (last_follow_post_id) REFERENCES posts (id)
        ON DELETE SET NULL ON UPDATE RESTRICT
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = 'AI 事件跟进任务';

-- -----------------------------------------------------------------------------
-- 5. 事件来源（首帖研究证据 + 后续查证引用；按 url_hash 去重）
-- -----------------------------------------------------------------------------
CREATE TABLE agent_follow_sources (
    id            CHAR(26)     NOT NULL COMMENT 'ULID',
    event_id      CHAR(26)     NOT NULL,
    url           VARCHAR(1024) NOT NULL,
    url_hash      CHAR(64)     NOT NULL COMMENT 'URL 归一化后 SHA-256',
    title         VARCHAR(500) NULL,
    publisher     VARCHAR(200) NULL COMMENT '来源域名',
    snippet_hash  CHAR(64)     NULL COMMENT '标题/摘要/正文证据指纹（判断来源是否更新）',
    first_seen_at DATETIME(3)  NOT NULL,
    last_seen_at  DATETIME(3)  NOT NULL,
    last_used_at  DATETIME(3)  NULL,
    used_count    INT          NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    UNIQUE KEY uk_agent_follow_sources_event_url (event_id, url_hash),
    KEY idx_agent_follow_sources_event (event_id),
    CONSTRAINT fk_agent_follow_sources_event FOREIGN KEY (event_id) REFERENCES agent_follow_events (id)
        ON DELETE CASCADE ON UPDATE RESTRICT
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = 'AI 事件跟进来源';

-- -----------------------------------------------------------------------------
-- 6. 事件检查记录（每次检查一条，含失败/无变化/进展/终局与 token 消耗）
-- -----------------------------------------------------------------------------
CREATE TABLE agent_follow_checks (
    id             CHAR(26)     NOT NULL COMMENT 'ULID（同时作为本次 agent_runs.id）',
    event_id       CHAR(26)     NOT NULL,
    agent_id       CHAR(26)     NOT NULL,
    check_token    CHAR(26)     NULL,
    checked_at     DATETIME(3)  NOT NULL,
    local_date     DATE         NOT NULL COMMENT 'AI 时区本地日期',
    outcome        VARCHAR(24)  NOT NULL,
    follow_post_id CHAR(26)     NULL,
    summary        VARCHAR(500) NULL,
    error          VARCHAR(500) NULL,
    tokens_in      INT          NOT NULL DEFAULT 0,
    tokens_out     INT          NOT NULL DEFAULT 0,
    created_at     DATETIME(3)  NOT NULL,
    PRIMARY KEY (id),
    KEY idx_agent_follow_checks_event_time (event_id, checked_at),
    KEY idx_agent_follow_checks_agent_time (agent_id, checked_at),
    CONSTRAINT fk_agent_follow_checks_event FOREIGN KEY (event_id) REFERENCES agent_follow_events (id)
        ON DELETE CASCADE ON UPDATE RESTRICT,
    CONSTRAINT fk_agent_follow_checks_agent FOREIGN KEY (agent_id) REFERENCES users (id)
        ON DELETE CASCADE ON UPDATE RESTRICT
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = 'AI 事件跟进检查记录';

-- -----------------------------------------------------------------------------
-- 7. 事件关联帖子（首帖 + 历次跟进帖；每帖最多归属一个事件）
-- -----------------------------------------------------------------------------
CREATE TABLE agent_follow_event_posts (
    id         CHAR(26)    NOT NULL COMMENT 'ULID',
    event_id   CHAR(26)    NOT NULL,
    post_id    CHAR(26)    NOT NULL,
    kind       VARCHAR(16) NOT NULL COMMENT 'ROOT / FOLLOW_UP',
    created_at DATETIME(3) NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_agent_follow_event_posts_post (post_id),
    KEY idx_agent_follow_event_posts_event (event_id),
    CONSTRAINT fk_agent_follow_event_posts_event FOREIGN KEY (event_id) REFERENCES agent_follow_events (id)
        ON DELETE CASCADE ON UPDATE RESTRICT,
    CONSTRAINT fk_agent_follow_event_posts_post FOREIGN KEY (post_id) REFERENCES posts (id)
        ON DELETE CASCADE ON UPDATE RESTRICT
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = 'AI 事件关联帖子';

-- -----------------------------------------------------------------------------
-- 8. 旧帖回填记录（哪篇旧帖已引用/标注哪篇跟进帖；唯一键保证重试不重复编辑）
-- -----------------------------------------------------------------------------
CREATE TABLE agent_follow_post_updates (
    id             CHAR(26)     NOT NULL COMMENT 'ULID',
    event_id       CHAR(26)     NOT NULL,
    target_post_id CHAR(26)     NOT NULL COMMENT '被编辑的旧帖',
    follow_post_id CHAR(26)     NOT NULL COMMENT '新跟进帖',
    kind           VARCHAR(16)  NOT NULL COMMENT 'PROGRESS / TERMINAL',
    summary        VARCHAR(500) NULL,
    created_at     DATETIME(3)  NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_agent_follow_post_updates_pair (target_post_id, follow_post_id),
    KEY idx_agent_follow_post_updates_event (event_id),
    KEY idx_agent_follow_post_updates_follow (follow_post_id),
    CONSTRAINT fk_agent_follow_post_updates_event FOREIGN KEY (event_id) REFERENCES agent_follow_events (id)
        ON DELETE CASCADE ON UPDATE RESTRICT,
    CONSTRAINT fk_agent_follow_post_updates_target FOREIGN KEY (target_post_id) REFERENCES posts (id)
        ON DELETE CASCADE ON UPDATE RESTRICT,
    CONSTRAINT fk_agent_follow_post_updates_follow FOREIGN KEY (follow_post_id) REFERENCES posts (id)
        ON DELETE CASCADE ON UPDATE RESTRICT
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = 'AI 跟进旧帖回填记录';
