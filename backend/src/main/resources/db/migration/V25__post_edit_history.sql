-- =============================================================================
-- V25__post_edit_history.sql
-- 帖子编辑历史快照：作者编辑 / AI 跟进回填在修改正文前保存编辑前版本，
-- 解决「多次编辑只留 edited_at、读者与管理员看不到改了什么」的问题。
--
-- 约定：ULID CHAR(26)、utf8mb4、DATETIME(3) 存 UTC、外键/唯一键/索引显式命名。
-- version 为编辑前的 posts.content_version；每次成功编辑版本号 +1，
-- 故 (post_id, version) 天然唯一。CREATE TABLE IF NOT EXISTS 保证可重复执行。
-- =============================================================================

SET NAMES utf8mb4;

CREATE TABLE IF NOT EXISTS post_edit_history (
    id             CHAR(26)    NOT NULL COMMENT 'ULID',
    post_id        CHAR(26)    NOT NULL COMMENT '被编辑帖子',
    version        INT         NOT NULL COMMENT '编辑前 content_version（快照对应的旧版本）',
    editor_user_id CHAR(26)    NOT NULL COMMENT '编辑者 users.id（作者本人或 AI 代理账号）',
    edit_type      VARCHAR(16) NOT NULL COMMENT 'AUTHOR / AI_FOLLOW_UP / ADMIN（预留）',
    title          VARCHAR(200) NULL COMMENT '编辑前标题',
    content        MEDIUMTEXT  NOT NULL COMMENT '编辑前正文（PLAIN 原文或净化后 HTML）',
    content_format VARCHAR(16) NOT NULL DEFAULT 'PLAIN' COMMENT '编辑前正文格式 PLAIN/HTML',
    created_at     DATETIME(3) NOT NULL COMMENT '快照时间（即本次编辑发生时间，UTC）',
    PRIMARY KEY (id),
    UNIQUE KEY uk_post_edit_history_post_version (post_id, version),
    KEY idx_post_edit_history_editor (editor_user_id),
    CONSTRAINT fk_post_edit_history_post FOREIGN KEY (post_id) REFERENCES posts (id)
        ON DELETE CASCADE ON UPDATE RESTRICT,
    CONSTRAINT fk_post_edit_history_editor FOREIGN KEY (editor_user_id) REFERENCES users (id)
        ON DELETE RESTRICT ON UPDATE RESTRICT
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '帖子编辑历史快照（编辑前版本）';
