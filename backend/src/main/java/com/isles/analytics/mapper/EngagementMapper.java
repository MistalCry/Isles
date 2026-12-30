package com.isles.analytics.mapper;

import com.isles.analytics.dto.MemberStatsResponse;
import com.isles.channel.mapper.ChannelStatsMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.time.LocalDate;
import java.time.LocalDateTime;

/** 留存与助手效果只输出频道汇总，不返回明细或账号。 */
@Mapper
public interface EngagementMapper {

    // 观察日落在所选的完整自然日中。入群与回访都先按人、日去重，避免同一天反复进出或刷新抬高留存。
    @Select(ChannelStatsMapper.JOIN_EVENTS + """
            , cohorts AS (SELECT DISTINCT user_id, stat_date FROM joins),
            visits AS (
                SELECT DISTINCT user_id, DATE(DATE_ADD(created_at, INTERVAL 8 HOUR)) AS visit_date
                FROM channel_view_logs WHERE channel_id = #{channelId} AND post_id IS NULL
                  AND created_at >= #{visitStart} AND created_at < #{to}
            )
            SELECT COUNT(CASE WHEN DATE_ADD(c.stat_date, INTERVAL 1 DAY) BETWEEN #{start} AND #{end} THEN 1 END) AS day1Eligible,
                   COUNT(v1.user_id) AS day1Returned,
                   COUNT(CASE WHEN DATE_ADD(c.stat_date, INTERVAL 7 DAY) BETWEEN #{start} AND #{end} THEN 1 END) AS day7Eligible,
                   COUNT(v7.user_id) AS day7Returned
            FROM cohorts c
            LEFT JOIN visits v1 ON c.user_id = v1.user_id AND v1.visit_date = DATE_ADD(c.stat_date, INTERVAL 1 DAY)
            LEFT JOIN visits v7 ON c.user_id = v7.user_id AND v7.visit_date = DATE_ADD(c.stat_date, INTERVAL 7 DAY)
            """)
    MemberStatsResponse.Retention retention(@Param("channelId") String channelId,
                                             @Param("from") LocalDateTime cohortStart,
                                             @Param("visitStart") LocalDateTime visitStart,
                                             @Param("to") LocalDateTime to,
                                             @Param("start") LocalDate start, @Param("end") LocalDate end);

    // 分别聚合帖子与任务，避免多条任务日志乘上帖子数。跳过、执行中均不计入成功率分母。
    @Select("""
            SELECT p.posts, p.interactions, t.successful, t.completed FROM (
                SELECT COUNT(*) AS posts, COALESCE(SUM(p.like_count + p.comment_count + p.share_count), 0) AS interactions
                FROM posts p JOIN channel_ai_settings s ON s.channel_id = p.channel_id AND s.assistant_user_id = p.author_id
                WHERE p.channel_id = #{channelId} AND p.status = 'PUBLISHED' AND p.deleted_at IS NULL
                  AND p.created_at >= #{from} AND p.created_at < #{to}
            ) p CROSS JOIN (
                SELECT COUNT(CASE WHEN status = 'SUCCESS' THEN 1 END) AS successful, COUNT(*) AS completed
                FROM ai_task_logs WHERE channel_id = #{channelId} AND status IN ('SUCCESS','FAILED')
                  AND finished_at >= #{from} AND finished_at < #{to}
            ) t
            """)
    MemberStatsResponse.Assistant assistant(@Param("channelId") String channelId,
                                            @Param("from") LocalDateTime from, @Param("to") LocalDateTime to);
}
