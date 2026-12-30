package com.isles.agent.follow.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.isles.agent.follow.entity.AgentFollowEventPost;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * 事件关联帖子数据访问（V22）。
 */
@Mapper
public interface AgentFollowEventPostMapper extends BaseMapper<AgentFollowEventPost> {

    @Select("""
            SELECT * FROM agent_follow_event_posts
            WHERE event_id = #{eventId}
            ORDER BY created_at ASC, id ASC
            """)
    List<AgentFollowEventPost> selectByEventId(@Param("eventId") String eventId);

    @Select("SELECT * FROM agent_follow_event_posts WHERE post_id = #{postId}")
    AgentFollowEventPost selectByPostId(@Param("postId") String postId);
}
