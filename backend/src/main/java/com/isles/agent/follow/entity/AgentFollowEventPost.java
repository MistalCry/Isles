package com.isles.agent.follow.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

/**
 * 事件关联帖子（表 {@code agent_follow_event_posts}，V22）：首帖 + 历次跟进帖。
 */
@Getter
@Setter
@TableName("agent_follow_event_posts")
public class AgentFollowEventPost {

    @TableId(type = IdType.INPUT)
    private String id;
    private String eventId;
    private String postId;
    private String kind;
    private LocalDateTime createdAt;

    public enum Kind {
        ROOT, FOLLOW_UP
    }
}
