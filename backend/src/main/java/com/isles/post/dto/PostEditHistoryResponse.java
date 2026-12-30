package com.isles.post.dto;

import java.time.Instant;

/**
 * 帖子编辑历史快照（编辑前版本）。仅作者本人与平台管理员可查看。
 *
 * @param version    编辑前 content_version
 * @param editorName 编辑者昵称（无昵称时为用户名，账号不存在时为 null）
 * @param editType   AUTHOR / AI_FOLLOW_UP / ADMIN
 * @param createdAt  快照时间（本次编辑发生时间）
 * @param title      编辑前标题
 * @param content    编辑前正文
 * @param contentFormat 快照时正文格式 PLAIN/HTML（帖子格式可能在编辑中变化，渲染快照以此为准，
 *                      不要用当前帖子的格式）
 */
public record PostEditHistoryResponse(
        int version,
        String editorName,
        String editType,
        Instant createdAt,
        String title,
        String content,
        String contentFormat
) {
}
