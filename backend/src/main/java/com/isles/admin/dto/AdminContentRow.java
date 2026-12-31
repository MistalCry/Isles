package com.isles.admin.dto;

import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

/**
 * 平台内容治理列表行（帖子/评论共用）。
 *
 * <p>正文只取前 200 字符做预览，避免把 MEDIUMTEXT 全量读进内存。
 */
@Getter
@Setter
public class AdminContentRow {

    private String id;
    private String targetType;
    private String channelId;
    private String authorId;
    /** 作者展示名（昵称优先、用户名兜底），后台列表不再只露用户 ID。 */
    private String authorName;
    private String title;
    private String contentPreview;
    private String status;
    private LocalDateTime createdAt;
    /** 复审队列专用（V26）：申请 id / 下架原因 / 申请时间。 */
    private String reviewId;
    private String moderationReason;
    private LocalDateTime requestedAt;
}
