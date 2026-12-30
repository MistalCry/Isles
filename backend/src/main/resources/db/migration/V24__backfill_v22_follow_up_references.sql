-- =============================================================================
-- V24__backfill_v22_follow_up_references.sql
-- 兼容 V22 中间版本：V22 曾把 AI 自动后续帖引用写入 post_references。
-- 只迁移能被 agent_follow_post_updates(target_post_id, follow_post_id) 精确识别的
-- 系统自动引用；其余 post_references 行（人工引用或无法识别的历史行）一律保持不动，
-- 不按标题/正文/时间等启发式猜测迁移。
--
-- 幂等：INSERT IGNORE + 按同一精确连接删除原 post_references 行。
-- 说明：V22 的自动引用按 existing.size() 追加在人工引用之后，删除这些自动行后
--       剩余人工引用的 sort 仍保持原顺序；事件已到期导致 agent_follow_post_updates
--       被级联删除的孤立历史行无法安全识别，不做迁移。
-- =============================================================================

SET NAMES utf8mb4;

INSERT IGNORE INTO post_follow_up_references (id, post_id, referenced_post_id, created_at)
SELECT r.id, r.post_id, r.referenced_post_id, COALESCE(u.created_at, r.created_at)
FROM post_references r
JOIN agent_follow_post_updates u
  ON u.target_post_id = r.post_id
 AND u.follow_post_id = r.referenced_post_id;

DELETE FROM post_references
WHERE EXISTS (
  SELECT 1
  FROM agent_follow_post_updates u
  WHERE u.target_post_id = post_references.post_id
    AND u.follow_post_id = post_references.referenced_post_id
);
