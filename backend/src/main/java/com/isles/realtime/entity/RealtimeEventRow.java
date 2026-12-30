package com.isles.realtime.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

/**
 * 实时事件日志行（表 {@code realtime_events}）：用于断线后按 seq 增量补拉。
 */
@Getter
@Setter
@TableName("realtime_events")
public class RealtimeEventRow {

    @TableId(type = IdType.AUTO)
    private Long seq;
    private String userId;
    private String eventId;
    private String type;
    private Integer version;
    private LocalDateTime ts;
    private String payload;
    private LocalDateTime createdAt;
}
