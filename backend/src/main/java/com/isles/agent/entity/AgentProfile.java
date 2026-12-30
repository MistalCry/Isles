package com.isles.agent.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

/**
 * AI 代理人设（表 {@code agent_profiles}，V13 / docs/12 §3.2）。
 *
 * <p>JSON 列（interests / activeHours / channels / toolsEnabled）按字符串存放，
 * 由服务层解析，避免为「可配的少量结构化数据」引入 TypeHandler。
 */
@Getter
@Setter
@TableName("agent_profiles")
public class AgentProfile {

    @TableId(type = IdType.INPUT)
    private String id;
    private String userId;
    private String displayName;
    private String bio;
    private String interests;
    private String tone;
    private String activeHours;
    /** AI 时区（V22，IANA，默认 UTC）：活跃时段与每日跟进检查按此时区解释。 */
    private String timezone;
    private Integer postsPerDay;
    private Integer commentsPerDay;
    private String channels;
    private String toolsEnabled;
    /** 指定模型配置（V14）；null = 跟随平台默认。模型被删除时库侧置空（ON DELETE SET NULL）。 */
    private String modelConfigId;
    private String status;
    private LocalDateTime lastRunAt;

    public enum Status {
        ACTIVE, PAUSED
    }
}
