package com.isles.post.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

/**
 * 帖子编辑历史快照（表 {@code post_edit_history}，V25）。
 *
 * <p>保存每次实际修改标题/正文之前的旧版本：{@code version} 为编辑前的
 * {@code posts.content_version}，与当前帖子版本号对照即可知道快照新旧。
 * 仅帖子作者本人与平台管理员可查看（见 PostEditHistoryService）。
 */
@Getter
@Setter
@TableName("post_edit_history")
public class PostEditHistory {

    @TableId(type = IdType.INPUT)
    private String id;
    private String postId;
    /** 编辑前 content_version。 */
    private Integer version;
    private String editorUserId;
    /** {@link EditType} 名称。 */
    private String editType;
    private String title;
    private String content;
    private String contentFormat;
    private LocalDateTime createdAt;

    public enum EditType {
        /** 作者本人编辑。 */
        AUTHOR,
        /** AI 事件跟进回填旧帖追加进展块。 */
        AI_FOLLOW_UP,
        /** 平台管理员编辑（预留，当前无入口）。 */
        ADMIN
    }
}
