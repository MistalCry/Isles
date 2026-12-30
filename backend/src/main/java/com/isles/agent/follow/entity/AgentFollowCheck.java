package com.isles.agent.follow.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 事件检查记录（表 {@code agent_follow_checks}，V22）。
 */
@Getter
@Setter
@TableName("agent_follow_checks")
public class AgentFollowCheck {

    @TableId(type = IdType.INPUT)
    private String id;
    private String eventId;
    private String agentId;
    private String checkToken;
    private LocalDateTime checkedAt;
    private LocalDate localDate;
    private String outcome;
    private String followPostId;
    private String summary;
    private String error;
    private Integer tokensIn;
    private Integer tokensOut;
    private LocalDateTime createdAt;

    public enum Outcome {
        NO_CHANGE, PROGRESS, TERMINAL, UNVERIFIED, FAILED, SKIPPED, CANCELLED
    }
}
