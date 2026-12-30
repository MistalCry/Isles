package com.isles.media.mapper;

import com.isles.media.entity.MediaFile;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * 媒体访问控制查询：不依赖额外的引用表，直接按当前内容关系判断。
 *
 * <p>旧文件可能没有 media_files 行（历史导入），因此关联 media_files 时使用 LEFT JOIN；
 * 新上传文件则要求内容作者与上传者一致，防止把别人的私有附件引用到自己的公开内容里。
 */
@Mapper
public interface MediaAccessMapper {

    record PostRef(String postId, String channelId) {
    }

    record DmRef(String userLowId, String userHighId) {
    }

    @Select("""
            SELECT * FROM media_files
            WHERE url = #{url} OR thumb_url = #{url}
            LIMIT 1
            """)
    MediaFile findByPath(@Param("url") String url);

    @Select("""
            SELECT EXISTS (
                       SELECT 1 FROM users WHERE avatar_url = #{url} AND deleted_at IS NULL
                   )
                OR EXISTS (
                       SELECT 1 FROM channels
                       WHERE (avatar_url = #{url} OR cover_url = #{url})
                         AND status = 'ACTIVE' AND deleted_at IS NULL
                   )
                OR EXISTS (
                       SELECT 1 FROM channel_apps a JOIN channels c ON c.id = a.channel_id
                       WHERE a.icon_url = #{url} AND c.status = 'ACTIVE' AND c.deleted_at IS NULL
                   )
                OR EXISTS (
                       SELECT 1 FROM channel_ai_settings s JOIN channels c ON c.id = s.channel_id
                       WHERE (s.avatar_url = #{url} OR s.cover_url = #{url})
                         AND c.status = 'ACTIVE' AND c.deleted_at IS NULL
                   )
                OR EXISTS (SELECT 1 FROM platform_settings WHERE setting_value LIKE CONCAT('%', #{url}, '%'))
            """)
    boolean isPublicAsset(@Param("url") String url);

    @Select("""
            SELECT DISTINCT p.id AS postId, p.channel_id AS channelId
            FROM posts p
            LEFT JOIN media_files mf ON mf.url = #{url} OR mf.thumb_url = #{url}
            WHERE p.status = 'PUBLISHED' AND p.deleted_at IS NULL
              AND (mf.id IS NULL OR p.author_id = mf.uploader_id)
              AND (
                  p.cover_url = #{url}
                  OR p.content LIKE CONCAT('%', #{url}, '%')
                  OR EXISTS (
                      SELECT 1 FROM post_media pm
                      WHERE pm.post_id = p.id AND (pm.url = #{url} OR pm.thumb_url = #{url})
                  )
              )
            """)
    List<PostRef> findPostRefs(@Param("url") String url);

    @Select("""
            SELECT DISTINCT p.id AS postId, p.channel_id AS channelId
            FROM comments c
            JOIN posts p ON p.id = c.post_id
            LEFT JOIN media_files mf ON mf.url = #{url} OR mf.thumb_url = #{url}
            WHERE c.status = 'PUBLISHED' AND c.deleted_at IS NULL
              AND p.status = 'PUBLISHED' AND p.deleted_at IS NULL
              AND (mf.id IS NULL OR c.author_id = mf.uploader_id)
              AND (
                  c.content LIKE CONCAT('%', #{url}, '%')
                  OR CAST(c.media AS CHAR) LIKE CONCAT('%', #{url}, '%')
              )
            """)
    List<PostRef> findCommentRefs(@Param("url") String url);

    @Select("""
            SELECT DISTINCT c.user_low_id AS userLowId, c.user_high_id AS userHighId
            FROM dm_messages m
            JOIN dm_conversations c ON c.id = m.conversation_id
            LEFT JOIN media_files mf ON mf.url = #{url} OR mf.thumb_url = #{url}
            WHERE (mf.id IS NULL OR m.sender_id = mf.uploader_id)
              AND (
                  m.payload LIKE CONCAT('%', #{url}, '%')
                  OR m.content LIKE CONCAT('%', #{url}, '%')
              )
            """)
    List<DmRef> findDmRefs(@Param("url") String url);

    @Select("""
            SELECT DISTINCT c.user_id AS userId
            FROM ai_messages m
            JOIN ai_conversations c ON c.id = m.conversation_id
            LEFT JOIN media_files mf ON mf.url = #{url} OR mf.thumb_url = #{url}
            WHERE c.deleted_at IS NULL
              AND (mf.id IS NULL OR c.user_id = mf.uploader_id)
              AND (
                  CAST(m.images AS CHAR) LIKE CONCAT('%', #{url}, '%')
                  OR m.content LIKE CONCAT('%', #{url}, '%')
              )
            """)
    List<String> findAiOwners(@Param("url") String url);
}
