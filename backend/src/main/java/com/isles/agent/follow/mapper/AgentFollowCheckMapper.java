package com.isles.agent.follow.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.isles.agent.follow.entity.AgentFollowCheck;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * 事件检查记录数据访问（V22）。
 */
@Mapper
public interface AgentFollowCheckMapper extends BaseMapper<AgentFollowCheck> {

    @Select("""
            SELECT * FROM agent_follow_checks
            WHERE event_id = #{eventId}
            ORDER BY checked_at DESC, id DESC
            LIMIT #{limit}
            """)
    List<AgentFollowCheck> selectRecent(@Param("eventId") String eventId, @Param("limit") int limit);
}
