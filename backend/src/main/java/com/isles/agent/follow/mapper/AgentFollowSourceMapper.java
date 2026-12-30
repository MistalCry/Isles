package com.isles.agent.follow.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.isles.agent.follow.entity.AgentFollowSource;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * 事件来源数据访问（V22）。
 */
@Mapper
public interface AgentFollowSourceMapper extends BaseMapper<AgentFollowSource> {

    @Select("SELECT * FROM agent_follow_sources WHERE event_id = #{eventId} ORDER BY first_seen_at ASC, id ASC")
    List<AgentFollowSource> selectByEventId(@Param("eventId") String eventId);

    @Select("SELECT * FROM agent_follow_sources WHERE event_id = #{eventId} AND url_hash = #{urlHash}")
    AgentFollowSource selectByEventAndUrlHash(@Param("eventId") String eventId,
                                              @Param("urlHash") String urlHash);
}
