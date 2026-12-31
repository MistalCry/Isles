package com.isles.post.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

/**
 * 下架帖二次审核申请（表 {@code post_review_requests}，V26）。
 *
 * <p>帖子状态本身保持 {@code HIDDEN} 不变，复审进度只记在本表：
 * PENDING 待审 / APPROVED 已通过（帖子恢复 PUBLISHED）/ REJECTED 已驳回 /
 * CANCELLED 管理员直接恢复等原因使申请失效。
 */
@Getter
@Setter
@TableName("post_review_requests")
public class PostReviewRequest {

    @TableId(type = IdType.INPUT)
    private String id;
    private String postId;
    private String authorId;
    private String status;
    /** 申请时帖子 content_version；驳回后作者须编辑（版本递增）才能再次申请。 */
    private Integer contentVersion;
    private String rejectReason;
    private LocalDateTime requestedAt;
    private LocalDateTime decidedAt;
    private String decidedBy;

    public enum Status {
        PENDING, APPROVED, REJECTED, CANCELLED
    }
}
