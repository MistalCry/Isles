package com.isles.channel.mapper;

import com.isles.channel.mapper.row.DateCountRow;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 数据中心聚合查询：从业务表按时间窗统计指标（无独立事件表时以明细表聚合，口径见 docs/03 第 8 章）。
 *
 * <p>所有查询均为只读参数化 SQL；统计任务可重复执行，结果按（频道 + 日期）upsert。
 */
@Mapper
public interface ChannelStatsMapper {

    @Select("""
            SELECT COUNT(*) FROM channel_members
            WHERE channel_id = #{channelId} AND status IN ('ACTIVE', 'MUTED')
            """)
    Long countActiveMembers(@Param("channelId") String channelId);

    /**
     * 入群按事件计数，审批通过由 member.join 记录。invite.accept 只有 INVITE 才是直接入群，
     * JOIN_REQUEST 仅代表提交申请。历史导入/漏记时按同一用户同一上海自然日的成员记录兜底。
     */
    String JOIN_EVENTS = """
            WITH audited_joins AS (
                SELECT actor_id AS user_id, DATE(DATE_ADD(created_at, INTERVAL 8 HOUR)) AS stat_date
                FROM channel_audit_logs
                WHERE channel_id = #{channelId} AND created_at >= #{from} AND created_at < #{to}
                  AND (action IN ('channel.create', 'member.join')
                       OR (action = 'invite.accept' AND target_type = 'INVITE'))
            ), joins AS (
                SELECT user_id, stat_date FROM audited_joins
                UNION ALL
                SELECT m.user_id, DATE(DATE_ADD(m.joined_at, INTERVAL 8 HOUR))
                FROM channel_members m
                WHERE m.channel_id = #{channelId} AND m.joined_at >= #{from} AND m.joined_at < #{to}
                  AND NOT EXISTS (
                      SELECT 1 FROM audited_joins a WHERE a.user_id = m.user_id
                        AND a.stat_date = DATE(DATE_ADD(m.joined_at, INTERVAL 8 HOUR))
                  )
            )
            """;

    @Select(JOIN_EVENTS + "SELECT COUNT(*) FROM joins")
    Long countMembersJoinedBetween(@Param("channelId") String channelId,
                                   @Param("from") LocalDateTime from,
                                   @Param("to") LocalDateTime to);

    @Select("""
            WITH audited_exits AS (
                SELECT target_id AS user_id, DATE(DATE_ADD(created_at, INTERVAL 8 HOUR)) AS stat_date
                FROM channel_audit_logs
                WHERE channel_id = #{channelId} AND created_at >= #{from} AND created_at < #{to}
                  AND action IN ('member.leave', 'member.remove') AND target_type = 'MEMBER'
            )
            SELECT (SELECT COUNT(*) FROM audited_exits) + COUNT(*)
            FROM channel_members m
            WHERE m.channel_id = #{channelId} AND m.updated_at >= #{from} AND m.updated_at < #{to}
              AND m.status IN ('LEFT', 'KICKED')
              AND NOT EXISTS (
                  SELECT 1 FROM audited_exits e WHERE e.user_id = m.user_id
                    AND e.stat_date = DATE(DATE_ADD(m.updated_at, INTERVAL 8 HOUR))
              )
            """)
    Long countMembersLeftBetween(@Param("channelId") String channelId,
                                 @Param("from") LocalDateTime from,
                                 @Param("to") LocalDateTime to);

    @Select("""
            SELECT COUNT(*) FROM posts
            WHERE channel_id = #{channelId} AND status = 'PUBLISHED'
              AND created_at >= #{from} AND created_at < #{to}
            """)
    Long countPostsBetween(@Param("channelId") String channelId,
                           @Param("from") LocalDateTime from,
                           @Param("to") LocalDateTime to);

    @Select("""
            SELECT COUNT(*) FROM comments c JOIN posts p ON p.id = c.post_id
            WHERE p.channel_id = #{channelId} AND c.status = 'PUBLISHED'
              AND c.created_at >= #{from} AND c.created_at < #{to}
            """)
    Long countCommentsBetween(@Param("channelId") String channelId,
                              @Param("from") LocalDateTime from,
                              @Param("to") LocalDateTime to);

    @Select("""
            SELECT COUNT(*) FROM post_likes pl JOIN posts p ON p.id = pl.post_id
            WHERE p.channel_id = #{channelId}
              AND pl.created_at >= #{from} AND pl.created_at < #{to}
            """)
    Long countPostLikesBetween(@Param("channelId") String channelId,
                               @Param("from") LocalDateTime from,
                               @Param("to") LocalDateTime to);

    @Select("""
            SELECT COUNT(*) FROM comment_likes cl
            JOIN comments c ON c.id = cl.comment_id
            JOIN posts p ON p.id = c.post_id
            WHERE p.channel_id = #{channelId}
              AND cl.created_at >= #{from} AND cl.created_at < #{to}
            """)
    Long countCommentLikesBetween(@Param("channelId") String channelId,
                                  @Param("from") LocalDateTime from,
                                  @Param("to") LocalDateTime to);

    /**
     * 分享次数以管理日志中的 post.share 动作为数据源（M1 分享无独立事件表）。
     */
    @Select("""
            SELECT COUNT(*) FROM channel_audit_logs
            WHERE channel_id = #{channelId} AND action = 'post.share'
              AND created_at >= #{from} AND created_at < #{to}
            """)
    Long countSharesBetween(@Param("channelId") String channelId,
                            @Param("from") LocalDateTime from,
                            @Param("to") LocalDateTime to);

    @Select(JOIN_EVENTS + """
            SELECT stat_date, COUNT(*) AS item_count FROM joins
            GROUP BY stat_date
            ORDER BY stat_date ASC
            """)
    List<DateCountRow> selectNewMemberTrend(@Param("channelId") String channelId,
                                            @Param("from") LocalDateTime from,
                                            @Param("to") LocalDateTime to);
}
