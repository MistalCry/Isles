package com.isles.agent.follow.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

/**
 * 事件来源（表 {@code agent_follow_sources}，V22）。
 */
@Getter
@Setter
@TableName("agent_follow_sources")
public class AgentFollowSource {

    @TableId(type = IdType.INPUT)
    private String id;
    private String eventId;
    private String url;
    private String urlHash;
    private String title;
    private String publisher;
    private String snippetHash;
    private LocalDateTime firstSeenAt;
    private LocalDateTime lastSeenAt;
    private LocalDateTime lastUsedAt;
    private Integer usedCount;
}
