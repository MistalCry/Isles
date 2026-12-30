package com.isles.agent.follow.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

/**
 * 旧帖回填记录（表 {@code agent_follow_post_updates}，V22）。
 *
 * <p>唯一键 {@code (target_post_id, follow_post_id)} 保证重试不会重复编辑同一篇旧帖。
 */
@Getter
@Setter
@TableName("agent_follow_post_updates")
public class AgentFollowPostUpdate {

    @TableId(type = IdType.INPUT)
    private String id;
    private String eventId;
    private String targetPostId;
    private String followPostId;
    private String kind;
    private String summary;
    private LocalDateTime createdAt;
}
