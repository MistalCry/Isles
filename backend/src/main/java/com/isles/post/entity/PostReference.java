package com.isles.post.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

/**
 * 帖子引用关系（表 {@code post_references}，V22）。
 *
 * <p>{@code postId} 引用 {@code referencedPostId}；列表/详情只读取一层引用，
 * 被引用帖再引用其他帖子时不会递归展开。
 */
@Getter
@Setter
@TableName("post_references")
public class PostReference {

    @TableId(type = IdType.INPUT)
    private String id;
    private String postId;
    private String referencedPostId;
    private Integer sort;
    private LocalDateTime createdAt;
}
