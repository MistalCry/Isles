package com.isles.media.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.isles.media.entity.MediaFile;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

/**
 * 媒体文件数据访问。
 */
@Mapper
public interface MediaFileMapper extends BaseMapper<MediaFile> {
    @Select("SELECT * FROM media_files WHERE id = #{id} AND uploader_id = #{userId} FOR UPDATE")
    MediaFile lockOwned(@Param("id") String id, @Param("userId") String userId);

    /**
     * 所有本站上传文件及其缩略图、首帧共用文件名中的 ULID。按 ID 查找，同时覆盖绝对地址、
     * 查询参数、JSON 中转义的路径和富文本正文。包括软删除或暂时下架的内容，避免恢复时丢图。
     */
    @Select("""
            SELECT EXISTS (SELECT 1 FROM users WHERE LOCATE(#{id}, avatar_url))
              OR EXISTS (SELECT 1 FROM channels WHERE LOCATE(#{id}, avatar_url)
                  OR LOCATE(#{id}, cover_url) OR LOCATE(#{id}, CAST(settings AS CHAR)))
              OR EXISTS (SELECT 1 FROM channel_apps WHERE LOCATE(#{id}, icon_url))
              OR EXISTS (SELECT 1 FROM channel_ai_settings WHERE LOCATE(#{id}, avatar_url)
                  OR LOCATE(#{id}, cover_url))
              OR EXISTS (SELECT 1 FROM post_media WHERE LOCATE(#{id}, url) OR LOCATE(#{id}, thumb_url))
              OR EXISTS (SELECT 1 FROM posts WHERE LOCATE(#{id}, cover_url) OR LOCATE(#{id}, content))
              OR EXISTS (SELECT 1 FROM comments WHERE LOCATE(#{id}, CAST(media AS CHAR))
                  OR LOCATE(#{id}, content) OR LOCATE(#{id}, CAST(emoji AS CHAR)))
              OR EXISTS (SELECT 1 FROM dm_messages WHERE LOCATE(#{id}, CAST(payload AS CHAR))
                  OR LOCATE(#{id}, content))
              OR EXISTS (SELECT 1 FROM ai_messages WHERE LOCATE(#{id}, CAST(images AS CHAR))
                  OR LOCATE(#{id}, CAST(sources AS CHAR)) OR LOCATE(#{id}, content))
              OR EXISTS (SELECT 1 FROM notifications WHERE LOCATE(#{id}, CAST(payload AS CHAR)))
              OR EXISTS (SELECT 1 FROM platform_settings WHERE LOCATE(#{id}, setting_value))
              OR EXISTS (SELECT 1 FROM media_files WHERE id != #{id}
                  AND (LOCATE(#{id}, url) OR LOCATE(#{id}, thumb_url) OR LOCATE(#{id}, storage_path)))
            """)
    boolean hasReferences(@Param("id") String id);

    @Update("""
            UPDATE media_files SET status = 'DELETED'
            WHERE id = #{id} AND uploader_id = #{userId} AND status = 'ACTIVE'
            """)
    int markDeleted(@Param("id") String id, @Param("userId") String userId);
}
