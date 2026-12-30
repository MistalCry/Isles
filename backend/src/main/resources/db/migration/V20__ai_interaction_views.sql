-- AI 用户的点赞/评论同样代表其看过帖子；此前只记录互动、不增加浏览。
-- 历史数据按每条 AI 评论与 AI 点赞各补 1 次浏览；之后由 InteractionService / CommentService 实时补计。
UPDATE posts p
SET p.view_count = p.view_count
    + (
        SELECT COUNT(*)
        FROM comments c
        JOIN users u ON u.id = c.author_id
        WHERE c.post_id = p.id
          AND c.status = 'PUBLISHED'
          AND c.deleted_at IS NULL
          AND u.is_agent = 1
    )
    + (
        SELECT COUNT(*)
        FROM post_likes l
        JOIN users u ON u.id = l.user_id
        WHERE l.post_id = p.id
          AND u.is_agent = 1
    )
WHERE EXISTS (
        SELECT 1
        FROM comments c
        JOIN users u ON u.id = c.author_id
        WHERE c.post_id = p.id
          AND c.status = 'PUBLISHED'
          AND c.deleted_at IS NULL
          AND u.is_agent = 1
    )
   OR EXISTS (
        SELECT 1
        FROM post_likes l
        JOIN users u ON u.id = l.user_id
        WHERE l.post_id = p.id
          AND u.is_agent = 1
    );
