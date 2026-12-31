package com.isles.post.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.isles.post.entity.Post;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 帖子数据访问：动态流 / 频道帖子流 / 搜索统一走参数化 SQL，游标分页。
 *
 * <p>热度公式（docs/03 §7）：{@code 点赞×3 + 评论×5 + 浏览×1}，M1 用 SQL 近似，不做时间衰减。
 */
@Mapper
public interface PostMapper extends BaseMapper<Post> {

    record CommentParticipants(String postId, long participantCount) {
    }

    @Select("""
            <script>
            SELECT post_id AS postId, COUNT(DISTINCT author_id) AS participantCount
            FROM comments
            WHERE status = 'PUBLISHED' AND deleted_at IS NULL AND post_id IN
              <foreach item="pid" collection="postIds" open="(" separator="," close=")">#{pid}</foreach>
            GROUP BY post_id
            </script>
            """)
    List<CommentParticipants> countCommentParticipants(@Param("postIds") List<String> postIds);

    /**
     * 频道帖子流 - 最新（含精华筛选）。
     *
     * <p><b>排除置顶帖</b>：置顶由 {@code GET /channels/{id}/posts/pinned} 单独提供，
     * 这里只返回普通流，避免置顶帖在「置顶区 + 列表首屏」重复出现；
     * 游标因此退化为单一 {@code id}，不再需要「置顶标记 + id」复合条件。
     */
    @Select("""
            <script>
            SELECT * FROM posts
            WHERE channel_id = #{channelId} AND status = 'PUBLISHED' AND deleted_at IS NULL
              AND is_pinned = 0
            <if test="boardId != null">AND board_id = #{boardId}</if>
            <if test="essenceOnly">AND is_essence = 1</if>
            <if test="cursorId != null">AND id &lt; #{cursorId}</if>
            ORDER BY id DESC
            LIMIT #{limit}
            </script>
            """)
    List<Post> selectChannelLatest(@Param("channelId") String channelId,
                                   @Param("boardId") String boardId,
                                   @Param("essenceOnly") boolean essenceOnly,
                                   @Param("cursorId") String cursorId,
                                   @Param("limit") int limit);

    /**
     * 我的帖子过滤：作者本人可见自己的已发布与已下架（HIDDEN）帖子，
     * 已删除（deleted_at 非空 / DELETED）永不返回；status 为空时两者都查。
     * keyword 为服务层已转义并包裹 % 的 LIKE 模式，匹配标题或正文。
     * 频道可见性条件保留：所在频道已解散/封禁或作者已退出私密频道时不展示。
     */
    String MY_POST_FILTER = """
            WHERE author_id = #{authorId} AND deleted_at IS NULL
            <choose>
              <when test="status != null">AND status = #{status}</when>
              <otherwise>AND status IN ('PUBLISHED', 'HIDDEN')</otherwise>
            </choose>
            <if test="channelId != null">AND channel_id = #{channelId}</if>
            <if test="keyword != null">AND (title LIKE #{keyword} ESCAPE '\\\\' OR content LIKE #{keyword} ESCAPE '\\\\')</if>
              AND EXISTS (
                  SELECT 1 FROM channels c
                  WHERE c.id = posts.channel_id AND c.status = 'ACTIVE' AND c.deleted_at IS NULL
                    AND (c.type = 'PUBLIC' OR c.visibility = 'PUBLIC_VISIBLE' OR EXISTS (
                        SELECT 1 FROM channel_members m WHERE m.channel_id = c.id
                          AND m.user_id = #{authorId} AND m.status IN ('ACTIVE', 'MUTED')
                    ))
              )
            """;

    /**
     * 我的帖子：支持频道/状态/关键词过滤与排序（sort 由服务层白名单校验后传入，
     * 取值 latest/oldest/views/comments，SQL 内 choose 展开，不拼接外部输入）。
     * 不参与置顶排序。
     */
    @Select("""
            <script>
            SELECT * FROM posts
            """ + MY_POST_FILTER + """
            <choose>
              <when test="sort == 'oldest'">ORDER BY created_at ASC, id ASC</when>
              <when test="sort == 'views'">ORDER BY view_count DESC, id DESC</when>
              <when test="sort == 'comments'">ORDER BY comment_count DESC, id DESC</when>
              <otherwise>ORDER BY created_at DESC, id DESC</otherwise>
            </choose>
            LIMIT #{limit} OFFSET #{offset}
            </script>
            """)
    List<Post> selectUserPosts(@Param("authorId") String authorId,
                               @Param("channelId") String channelId,
                               @Param("status") String status,
                               @Param("keyword") String keyword,
                               @Param("sort") String sort,
                               @Param("limit") int limit,
                               @Param("offset") int offset);

    @Select("""
            <script>
            SELECT COUNT(*) FROM posts
            """ + MY_POST_FILTER + """
            </script>
            """)
    long countUserPosts(@Param("authorId") String authorId,
                        @Param("channelId") String channelId,
                        @Param("status") String status,
                        @Param("keyword") String keyword);

    /**
     * 频道置顶帖：按置顶时间倒序，最多 20 条（docs/03 FR-POST-05）。
     */
    @Select("""
            <script>
            SELECT * FROM posts
            WHERE channel_id = #{channelId} AND status = 'PUBLISHED' AND deleted_at IS NULL
              AND is_pinned = 1
            <if test="boardId != null">AND board_id = #{boardId}</if>
            ORDER BY pinned_at DESC, id DESC
            LIMIT #{limit}
            </script>
            """)
    List<Post> selectChannelPinned(@Param("channelId") String channelId,
                                   @Param("boardId") String boardId,
                                   @Param("limit") int limit);

    /**
     * 频道帖子流 - 热门（热度游标）。
     */
    @Select("""
            <script>
            SELECT * FROM posts
            WHERE channel_id = #{channelId} AND status = 'PUBLISHED' AND deleted_at IS NULL
            <if test="boardId != null">AND board_id = #{boardId}</if>
            <if test="essenceOnly">AND is_essence = 1</if>
            <if test="cursorScore != null">
              AND ((view_count + like_count * 3 + comment_count * 5) &lt; #{cursorScore}
                   OR ((view_count + like_count * 3 + comment_count * 5) = #{cursorScore} AND id &lt; #{cursorId}))
            </if>
            ORDER BY (view_count + like_count * 3 + comment_count * 5) DESC, id DESC
            LIMIT #{limit}
            </script>
            """)
    List<Post> selectChannelHot(@Param("channelId") String channelId,
                                @Param("boardId") String boardId,
                                @Param("essenceOnly") boolean essenceOnly,
                                @Param("cursorScore") Long cursorScore,
                                @Param("cursorId") String cursorId,
                                @Param("limit") int limit);

    /**
     * 已加入频道的动态 - 最新。
     */
    @Select("""
            <script>
            SELECT * FROM posts
            WHERE status = 'PUBLISHED' AND deleted_at IS NULL
              AND channel_id IN
              <foreach item="cid" collection="channelIds" open="(" separator="," close=")">#{cid}</foreach>
            <if test="cursorId != null">AND id &lt; #{cursorId}</if>
            ORDER BY id DESC
            LIMIT #{limit}
            </script>
            """)
    List<Post> selectFeedLatest(@Param("channelIds") List<String> channelIds,
                                @Param("cursorId") String cursorId,
                                @Param("limit") int limit);

    /**
     * 已加入频道的动态 - 热门。
     */
    @Select("""
            <script>
            SELECT * FROM posts
            WHERE status = 'PUBLISHED' AND deleted_at IS NULL
              AND channel_id IN
              <foreach item="cid" collection="channelIds" open="(" separator="," close=")">#{cid}</foreach>
            <if test="cursorScore != null">
              AND ((view_count + like_count * 3 + comment_count * 5) &lt; #{cursorScore}
                   OR ((view_count + like_count * 3 + comment_count * 5) = #{cursorScore} AND id &lt; #{cursorId}))
            </if>
            ORDER BY (view_count + like_count * 3 + comment_count * 5) DESC, id DESC
            LIMIT #{limit}
            </script>
            """)
    List<Post> selectFeedHot(@Param("channelIds") List<String> channelIds,
                             @Param("cursorScore") Long cursorScore,
                             @Param("cursorId") String cursorId,
                             @Param("limit") int limit);

    /**
     * 全站搜索帖子：仅返回公开频道下的已发布帖子（docs/03 FR-SRCH-09）。
     */
    @Select("""
            <script>
            SELECT p.* FROM posts p
            JOIN channels c ON c.id = p.channel_id
            WHERE p.status = 'PUBLISHED' AND p.deleted_at IS NULL
              AND c.status = 'ACTIVE' AND c.deleted_at IS NULL
              AND (c.type = 'PUBLIC' OR c.visibility = 'PUBLIC_VISIBLE')
              AND (p.title LIKE #{pattern} OR p.content LIKE #{pattern})
            <if test="cursorId != null">AND p.id &lt; #{cursorId}</if>
            ORDER BY p.id DESC
            LIMIT #{limit}
            </script>
            """)
    List<Post> searchVisiblePosts(@Param("pattern") String pattern,
                                  @Param("cursorId") String cursorId,
                                  @Param("limit") int limit);

    /** 全站搜索可见帖子总数（与 searchVisiblePosts 同口径，供搜索 tab 计数）。 */
    @Select("""
            SELECT COUNT(*) FROM posts p
            JOIN channels c ON c.id = p.channel_id
            WHERE p.status = 'PUBLISHED' AND p.deleted_at IS NULL
              AND c.status = 'ACTIVE' AND c.deleted_at IS NULL
              AND (c.type = 'PUBLIC' OR c.visibility = 'PUBLIC_VISIBLE')
              AND (p.title LIKE #{pattern} OR p.content LIKE #{pattern})
            """)
    long countSearchVisiblePosts(@Param("pattern") String pattern);

    /**
     * 全站搜索帖子 - 最新（可见频道 ID 由服务层预先取出）。
     * 与 JOIN 版本语义一致；配合 (status, deleted_at, id) 索引可倒序扫描并提前结束。
     */
    @Select("""
            <script>
            SELECT p.* FROM posts p
            WHERE p.status = 'PUBLISHED' AND p.deleted_at IS NULL
              AND p.channel_id IN
              <foreach item="cid" collection="channelIds" open="(" separator="," close=")">#{cid}</foreach>
              AND (p.title LIKE #{pattern} OR p.content LIKE #{pattern})
            <if test="cursorId != null">AND p.id &lt; #{cursorId}</if>
            ORDER BY p.id DESC
            LIMIT #{limit}
            </script>
            """)
    List<Post> searchVisiblePostsInChannels(@Param("pattern") String pattern,
                                            @Param("channelIds") List<String> channelIds,
                                            @Param("cursorId") String cursorId,
                                            @Param("limit") int limit);

    /**
     * 内容管理列表：关键词/发帖人/板块/状态/时间筛选，ULID 游标分页（含已删除/隐藏）。
     */
    @Select("""
            <script>
            SELECT * FROM posts
            WHERE channel_id = #{channelId}
            <if test="status != null">AND status = #{status}</if>
            <if test="keywordPattern != null">AND (title LIKE #{keywordPattern} OR content LIKE #{keywordPattern})</if>
            <if test="authorId != null">AND author_id = #{authorId}</if>
            <if test="boardId != null">AND board_id = #{boardId}</if>
            <if test="from != null">AND created_at &gt;= #{from}</if>
            <if test="to != null">AND created_at &lt; #{to}</if>
            <if test="cursorId != null">AND id &lt; #{cursorId}</if>
            ORDER BY id DESC
            LIMIT #{limit}
            </script>
            """)
    List<Post> selectChannelManage(@Param("channelId") String channelId,
                                   @Param("status") String status,
                                   @Param("keywordPattern") String keywordPattern,
                                   @Param("authorId") String authorId,
                                   @Param("boardId") String boardId,
                                   @Param("from") LocalDateTime from,
                                   @Param("to") LocalDateTime to,
                                   @Param("cursorId") String cursorId,
                                   @Param("limit") int limit);

    /**
     * 内容管理列表 - 偏移分页（管理端 page/size）。
     */
    @Select("""
            <script>
            SELECT * FROM posts
            WHERE channel_id = #{channelId}
            <if test="status != null">AND status = #{status}</if>
            <if test="keywordPattern != null">AND (title LIKE #{keywordPattern} OR content LIKE #{keywordPattern})</if>
            <if test="authorId != null">AND author_id = #{authorId}</if>
            <if test="boardId != null">AND board_id = #{boardId}</if>
            <if test="from != null">AND created_at &gt;= #{from}</if>
            <if test="to != null">AND created_at &lt; #{to}</if>
            ORDER BY id DESC
            LIMIT #{limit} OFFSET #{offset}
            </script>
            """)
    List<Post> selectChannelManageOffset(@Param("channelId") String channelId,
                                         @Param("status") String status,
                                         @Param("keywordPattern") String keywordPattern,
                                         @Param("authorId") String authorId,
                                         @Param("boardId") String boardId,
                                         @Param("from") LocalDateTime from,
                                         @Param("to") LocalDateTime to,
                                         @Param("offset") int offset,
                                         @Param("limit") int limit);

    /**
     * 内容管理列表总数（与 {@link #selectChannelManageOffset} 条件一致）。
     */
    @Select("""
            <script>
            SELECT COUNT(*) FROM posts
            WHERE channel_id = #{channelId}
            <if test="status != null">AND status = #{status}</if>
            <if test="keywordPattern != null">AND (title LIKE #{keywordPattern} OR content LIKE #{keywordPattern})</if>
            <if test="authorId != null">AND author_id = #{authorId}</if>
            <if test="boardId != null">AND board_id = #{boardId}</if>
            <if test="from != null">AND created_at &gt;= #{from}</if>
            <if test="to != null">AND created_at &lt; #{to}</if>
            </script>
            """)
    long countChannelManage(@Param("channelId") String channelId,
                            @Param("status") String status,
                            @Param("keywordPattern") String keywordPattern,
                            @Param("authorId") String authorId,
                            @Param("boardId") String boardId,
                            @Param("from") LocalDateTime from,
                            @Param("to") LocalDateTime to);

    /**
     * 全站热门讨论：公开频道下已发布帖子，热度 = (浏览 + 点赞×3 + 评论×5) / (小时数 + 2)^1.5。
     * 游标使用"热度分 × 1e6 取整" + ULID，避免浮点数游标不稳定。
     */
    @Select("""
            <script>
            SELECT p.* FROM posts p
            WHERE p.status = 'PUBLISHED' AND p.deleted_at IS NULL
              AND p.created_at &gt;= #{since}
              AND EXISTS (
                  SELECT 1 FROM channels c
                  WHERE c.id = p.channel_id AND c.status = 'ACTIVE' AND c.deleted_at IS NULL
                    AND (c.type = 'PUBLIC' OR c.visibility = 'PUBLIC_VISIBLE')
              )
            <if test="cursorScore != null">
              AND (FLOOR(1000000 * (p.view_count + p.like_count * 3 + p.comment_count * 5)
                         / POW(TIMESTAMPDIFF(HOUR, p.created_at, UTC_TIMESTAMP()) + 2, 1.5)) &lt; #{cursorScore}
                   OR (FLOOR(1000000 * (p.view_count + p.like_count * 3 + p.comment_count * 5)
                         / POW(TIMESTAMPDIFF(HOUR, p.created_at, UTC_TIMESTAMP()) + 2, 1.5)) = #{cursorScore}
                       AND p.id &lt; #{cursorId}))
            </if>
            ORDER BY FLOOR(1000000 * (p.view_count + p.like_count * 3 + p.comment_count * 5)
                           / POW(TIMESTAMPDIFF(HOUR, p.created_at, UTC_TIMESTAMP()) + 2, 1.5)) DESC,
                     p.id DESC
            LIMIT #{limit}
            </script>
            """)
    List<Post> selectHotGlobal(@Param("cursorScore") Long cursorScore,
                               @Param("cursorId") String cursorId,
                               @Param("since") LocalDateTime since,
                               @Param("limit") int limit);

    /**
     * 搜索帖子 - 相关度排序（标题命中优先），偏移分页。
     */
    @Select("""
            SELECT p.* FROM posts p
            JOIN channels c ON c.id = p.channel_id
            WHERE p.status = 'PUBLISHED' AND p.deleted_at IS NULL
              AND c.status = 'ACTIVE' AND c.deleted_at IS NULL
              AND (c.type = 'PUBLIC' OR c.visibility = 'PUBLIC_VISIBLE')
              AND (p.title LIKE #{pattern} OR p.content LIKE #{pattern})
            ORDER BY (p.title LIKE #{pattern}) DESC, p.like_count DESC, p.id DESC
            LIMIT #{limit} OFFSET #{offset}
            """)
    List<Post> searchVisiblePostsByRelevance(@Param("pattern") String pattern,
                                             @Param("offset") int offset,
                                             @Param("limit") int limit);

    /**
     * 频道内搜索 - 相关度排序。
     */
    @Select("""
            <script>
            SELECT * FROM posts
            WHERE channel_id = #{channelId} AND status = 'PUBLISHED' AND deleted_at IS NULL
              AND (title LIKE #{pattern} OR content LIKE #{pattern})
            <if test="boardId != null">AND board_id = #{boardId}</if>
            ORDER BY (title LIKE #{pattern}) DESC, like_count DESC, id DESC
            LIMIT #{limit} OFFSET #{offset}
            </script>
            """)
    List<Post> searchInChannelByRelevance(@Param("channelId") String channelId,
                                          @Param("boardId") String boardId,
                                          @Param("pattern") String pattern,
                                          @Param("offset") int offset,
                                          @Param("limit") int limit);

    /**
     * 频道内搜索 - 最新排序。
     */
    @Select("""
            <script>
            SELECT * FROM posts
            WHERE channel_id = #{channelId} AND status = 'PUBLISHED' AND deleted_at IS NULL
              AND (title LIKE #{pattern} OR content LIKE #{pattern})
            <if test="boardId != null">AND board_id = #{boardId}</if>
            ORDER BY id DESC
            LIMIT #{limit} OFFSET #{offset}
            </script>
            """)
    List<Post> searchInChannelLatest(@Param("channelId") String channelId,
                                     @Param("boardId") String boardId,
                                     @Param("pattern") String pattern,
                                     @Param("offset") int offset,
                                     @Param("limit") int limit);

    /** 频道内搜索总数（与 searchInChannel* 同口径）。 */
    @Select("""
            <script>
            SELECT COUNT(*) FROM posts
            WHERE channel_id = #{channelId} AND status = 'PUBLISHED' AND deleted_at IS NULL
              AND (title LIKE #{pattern} OR content LIKE #{pattern})
            <if test="boardId != null">AND board_id = #{boardId}</if>
            </script>
            """)
    long countSearchInChannel(@Param("channelId") String channelId,
                              @Param("boardId") String boardId,
                              @Param("pattern") String pattern);

    /**
     * 推荐规则：候选频道在时间窗内的新增帖子数。
     */
    @Select("""
            <script>
            SELECT channel_id, COUNT(*) AS post_count FROM posts
            WHERE channel_id IN
                <foreach item="cid" collection="channelIds" open="(" separator="," close=")">#{cid}</foreach>
              AND status = 'PUBLISHED' AND deleted_at IS NULL
              AND created_at &gt;= #{since}
            GROUP BY channel_id
            </script>
            """)
    List<com.isles.post.mapper.row.ChannelPostCountRow> countPostsByChannelIdsSince(
            @Param("channelIds") List<String> channelIds,
            @Param("since") LocalDateTime since);

    /**
     * 内容分析 - Top 帖子（按浏览量）。
     */
    @Select("""
            SELECT * FROM posts
            WHERE channel_id = #{channelId} AND status = 'PUBLISHED' AND deleted_at IS NULL
            ORDER BY view_count DESC, like_count DESC, id DESC
            LIMIT #{limit}
            """)
    List<Post> selectTopPosts(@Param("channelId") String channelId, @Param("limit") int limit);

    /**
     * 内容分析 - 板块分布。
     */
    @Select("""
            SELECT p.board_id AS board_id, b.name AS board_name, COUNT(*) AS post_count
            FROM posts p JOIN boards b ON b.id = p.board_id
            WHERE p.channel_id = #{channelId} AND p.status = 'PUBLISHED' AND p.deleted_at IS NULL
            GROUP BY p.board_id, b.name
            ORDER BY post_count DESC
            """)
    List<com.isles.post.mapper.row.BoardPostCountRow> countPostsByBoard(@Param("channelId") String channelId);

    /** 当前读，不能使用事务开始时的快照。暂时下架的置顶帖保留名额，避免恢复时突破上限。 */
    @Select("""
            SELECT id FROM posts
            WHERE channel_id = #{channelId} AND is_pinned = 1 AND status != 'DELETED' AND deleted_at IS NULL
            FOR UPDATE
            """)
    List<String> selectReservedPinIds(@Param("channelId") String channelId);

    /** 仅更新作者可编辑字段，避免并发编辑覆盖置顶、删除、下架状态及实时互动计数。 */
    @Update("""
            UPDATE posts SET title = #{title,jdbcType=VARCHAR}, content = #{content},
                             content_format = #{contentFormat},
                             cover_url = #{coverUrl,jdbcType=VARCHAR}, edited_at = #{editedAt},
                             content_version = content_version + 1, updated_at = #{updatedAt}
            WHERE id = #{id} AND author_id = #{authorId} AND status IN ('PUBLISHED', 'HIDDEN')
              AND deleted_at IS NULL
              AND content_version = #{contentVersion}
            """)
    int updateAuthorContent(Post post);

    /** 当前读并锁定帖子行（AI 跟进回填旧帖时读取最新正文，保留人工编辑）。 */
    @Select("SELECT * FROM posts WHERE id = #{id} FOR UPDATE")
    Post selectByIdForUpdate(@Param("id") String id);

    @Update("""
            UPDATE posts SET is_pinned = #{pinned}, pinned_at = #{pinnedAt}, updated_at = CURRENT_TIMESTAMP(3)
            WHERE id = #{id} AND deleted_at IS NULL AND status != 'DELETED'
              AND (#{pinned} = 0 OR status = 'PUBLISHED')
            """)
    int updatePinned(@Param("id") String id, @Param("pinned") boolean pinned,
                     @Param("pinnedAt") LocalDateTime pinnedAt);

    @Update("""
            UPDATE posts SET is_essence = #{essence}, updated_at = CURRENT_TIMESTAMP(3)
            WHERE id = #{id}
            """)
    int updateEssence(@Param("id") String id, @Param("essence") boolean essence);

    @Update("""
            UPDATE posts SET status = 'DELETED', deleted_at = CURRENT_TIMESTAMP(3), updated_at = CURRENT_TIMESTAMP(3)
            WHERE id = #{id} AND deleted_at IS NULL AND status != 'DELETED'
            """)
    int softDelete(@Param("id") String id);

    @Update("""
            UPDATE posts SET view_count = view_count + 1, updated_at = CURRENT_TIMESTAMP(3)
            WHERE id = #{id}
            """)
    int addViewCount(@Param("id") String id);

    @Update("""
            UPDATE posts SET like_count = GREATEST(like_count + #{delta}, 0), updated_at = CURRENT_TIMESTAMP(3)
            WHERE id = #{id}
            """)
    int addLikeCount(@Param("id") String id, @Param("delta") int delta);

    @Update("""
            UPDATE posts SET comment_count = GREATEST(comment_count + #{delta}, 0), updated_at = CURRENT_TIMESTAMP(3)
            WHERE id = #{id}
            """)
    int addCommentCount(@Param("id") String id, @Param("delta") int delta);

    @Update("""
            UPDATE posts SET share_count = share_count + 1, updated_at = CURRENT_TIMESTAMP(3)
            WHERE id = #{id}
            """)
    int addShareCount(@Param("id") String id);
}
