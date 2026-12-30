package com.isles.agent.follow.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.isles.agent.follow.entity.AgentFollowPostUpdate;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/**
 * 旧帖回填记录数据访问（V22）。
 */
@Mapper
public interface AgentFollowPostUpdateMapper extends BaseMapper<AgentFollowPostUpdate> {

    @Select("""
            SELECT * FROM agent_follow_post_updates
            WHERE target_post_id = #{targetPostId} AND follow_post_id = #{followPostId}
            """)
    AgentFollowPostUpdate selectByPair(@Param("targetPostId") String targetPostId,
                                       @Param("followPostId") String followPostId);
}
