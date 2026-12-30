package com.isles.post.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

/**
 * AI 自动后续帖引用（表 {@code post_follow_up_references}，V23）。
 *
 * <p>与人工引用 {@code post_references} 分离：不占用人工 10 条引用上限，
 * 不被普通编辑清除，也不随事件到期删除。
 */
@Getter
@Setter
@TableName("post_follow_up_references")
public class PostFollowUpReference {

    @TableId(type = IdType.INPUT)
    private String id;
    private String postId;
    private String referencedPostId;
    private LocalDateTime createdAt;
}
