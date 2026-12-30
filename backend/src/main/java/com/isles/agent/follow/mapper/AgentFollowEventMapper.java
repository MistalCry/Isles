package com.isles.agent.follow.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.isles.agent.follow.entity.AgentFollowEvent;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 事件跟进任务数据访问（V22）。
 */
@Mapper
public interface AgentFollowEventMapper extends BaseMapper<AgentFollowEvent> {

    @Select("SELECT * FROM agent_follow_events WHERE root_post_id = #{rootPostId}")
    AgentFollowEvent selectByRootPostId(@Param("rootPostId") String rootPostId);

    @Select("SELECT * FROM agent_follow_events WHERE id = #{id} FOR UPDATE")
    AgentFollowEvent selectForUpdate(@Param("id") String id);

    @Select("""
            <script>
            SELECT * FROM agent_follow_events
            WHERE agent_id = #{agentId}
              AND status = 'TRACKING'
              AND next_check_at IS NOT NULL
              AND next_check_at &lt;= #{now}
              AND expires_at &gt; #{now}
            ORDER BY next_check_at ASC, id ASC
            LIMIT #{limit}
            </script>
            """)
    List<AgentFollowEvent> selectDueByAgent(@Param("agentId") String agentId,
                                            @Param("now") LocalDateTime now,
                                            @Param("limit") int limit);

    /**
     * 原子抢占：同一事件同一时刻只允许一个执行者；陈旧 CHECKING 锁可被回收。
     */
    @Update("""
            <script>
            UPDATE agent_follow_events
            SET check_state = 'CHECKING', check_token = #{token}, check_claimed_at = #{now},
                updated_at = #{now}
            WHERE id = #{id}
              AND status = 'TRACKING'
              AND next_check_at IS NOT NULL
              AND next_check_at &lt;= #{now}
              AND expires_at &gt; #{now}
              AND (check_state = 'IDLE' OR check_claimed_at IS NULL OR check_claimed_at &lt; #{staleBefore})
            </script>
            """)
    int claim(@Param("id") String id, @Param("token") String token, @Param("now") LocalDateTime now,
              @Param("staleBefore") LocalDateTime staleBefore);

    /**
     * 释放抢占并记录本次检查结果（无新帖场景）。
     */
    @Update("""
            UPDATE agent_follow_events
            SET check_state = 'IDLE', check_token = NULL, check_claimed_at = NULL,
                last_checked_at = #{checkedAt}, last_check_outcome = #{outcome},
                last_check_error = #{error}, next_check_at = #{nextCheckAt}, updated_at = #{now}
            WHERE id = #{id} AND check_token = #{token}
            """)
    int releaseAndSchedule(@Param("id") String id, @Param("token") String token,
                           @Param("checkedAt") LocalDateTime checkedAt, @Param("outcome") String outcome,
                           @Param("error") String error, @Param("nextCheckAt") LocalDateTime nextCheckAt,
                           @Param("now") LocalDateTime now);

    /**
     * 未抢占时记录一次跳过（例如禁言/权限暂时受限）：只在无人持有锁时更新。
     */
    @Update("""
            UPDATE agent_follow_events
            SET last_checked_at = #{checkedAt}, last_check_outcome = #{outcome},
                last_check_error = #{error}, next_check_at = #{nextCheckAt}, updated_at = #{now}
            WHERE id = #{id} AND status = 'TRACKING' AND check_state = 'IDLE' AND check_token IS NULL
            """)
    int scheduleWithoutClaim(@Param("id") String id, @Param("checkedAt") LocalDateTime checkedAt,
                             @Param("outcome") String outcome, @Param("error") String error,
                             @Param("nextCheckAt") LocalDateTime nextCheckAt,
                             @Param("now") LocalDateTime now);

    /**
     * 发布跟进帖后更新任务：进度 +1，终局停止，否则安排下一天。
     */
    @Update("""
            UPDATE agent_follow_events
            SET status = #{status}, next_check_at = #{nextCheckAt},
                check_state = 'IDLE', check_token = NULL, check_claimed_at = NULL,
                last_checked_at = #{checkedAt}, last_check_outcome = #{outcome}, last_check_error = NULL,
                progress_count = progress_count + 1, last_progress_at = #{checkedAt},
                last_follow_post_id = #{followPostId}, last_progress_fingerprint = #{fingerprint},
                updated_at = #{now}
            WHERE id = #{id} AND check_token = #{token} AND status = 'TRACKING'
            """)
    int markProgress(@Param("id") String id, @Param("token") String token,
                     @Param("status") String status, @Param("nextCheckAt") LocalDateTime nextCheckAt,
                     @Param("checkedAt") LocalDateTime checkedAt, @Param("outcome") String outcome,
                     @Param("followPostId") String followPostId, @Param("fingerprint") String fingerprint,
                     @Param("now") LocalDateTime now);

    @Update("""
            UPDATE agent_follow_events
            SET status = 'CANCELLED', next_check_at = NULL,
                check_state = 'IDLE', check_token = NULL, check_claimed_at = NULL,
                last_checked_at = #{now}, last_check_outcome = 'CANCELLED', last_check_error = #{reason},
                updated_at = #{now}
            WHERE id = #{id} AND status = 'TRACKING'
            """)
    int cancel(@Param("id") String id, @Param("reason") String reason, @Param("now") LocalDateTime now);

    /**
     * 到期删除任务（子表级联删除）；不依赖代理当天是否上线/处于活跃时段。
     */
    @Update("""
            <script>
            DELETE FROM agent_follow_events
            WHERE expires_at &lt;= #{now}
              AND (check_state = 'IDLE' OR check_claimed_at IS NULL OR check_claimed_at &lt; #{staleBefore})
            </script>
            """)
    int deleteExpired(@Param("now") LocalDateTime now, @Param("staleBefore") LocalDateTime staleBefore);

    @Select("SELECT * FROM agent_follow_events WHERE agent_id = #{agentId} ORDER BY created_at DESC, id DESC")
    List<AgentFollowEvent> selectByAgent(@Param("agentId") String agentId);
}
