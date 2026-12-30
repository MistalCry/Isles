package com.isles.agent.follow.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

/**
 * AI 事件跟进任务（表 {@code agent_follow_events}，V22）。
 */
@Getter
@Setter
@TableName("agent_follow_events")
public class AgentFollowEvent {

    @TableId(type = IdType.INPUT)
    private String id;
    private String agentId;
    private String channelId;
    private String boardId;
    private String rootPostId;
    private String title;
    private String searchTopic;
    private String horizon;
    private String status;
    private LocalDateTime expiresAt;
    private LocalDateTime nextCheckAt;
    private LocalDateTime lastCheckedAt;
    private String lastCheckOutcome;
    private String lastCheckError;
    private String checkState;
    private String checkToken;
    private LocalDateTime checkClaimedAt;
    private Integer progressCount;
    private LocalDateTime lastProgressAt;
    private String lastFollowPostId;
    private String lastProgressFingerprint;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    public enum Status {
        TRACKING, COMPLETED, CANCELLED
    }

    public enum Horizon {
        NORMAL(7), LONG(14);

        private final int days;

        Horizon(int days) {
            this.days = days;
        }

        public int days() {
            return days;
        }

        public static Horizon parse(String value) {
            if (value == null || value.isBlank()) {
                return NORMAL;
            }
            return LONG.name().equalsIgnoreCase(value.trim()) ? LONG : NORMAL;
        }
    }

    public enum CheckState {
        IDLE, CHECKING
    }
}
