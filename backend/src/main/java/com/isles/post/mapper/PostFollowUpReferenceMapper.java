package com.isles.post.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.isles.post.entity.PostFollowUpReference;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * AI 自动后续帖引用数据访问（V23）：列表按时间倒序批量查询。
 */
@Mapper
public interface PostFollowUpReferenceMapper extends BaseMapper<PostFollowUpReference> {

    @Select("""
            <script>
            SELECT * FROM post_follow_up_references
            WHERE post_id IN
              <foreach item="pid" collection="postIds" open="(" separator="," close=")">#{pid}</foreach>
            ORDER BY post_id ASC, created_at DESC, id DESC
            </script>
            """)
    List<PostFollowUpReference> selectByPostIds(@Param("postIds") List<String> postIds);

    @Select("""
            SELECT * FROM post_follow_up_references
            WHERE post_id = #{postId}
            ORDER BY created_at DESC, id DESC
            """)
    List<PostFollowUpReference> selectByPostId(@Param("postId") String postId);

    @Select("""
            SELECT * FROM post_follow_up_references
            WHERE post_id = #{postId} AND referenced_post_id = #{referencedPostId}
            """)
    PostFollowUpReference selectByPair(@Param("postId") String postId,
                                       @Param("referencedPostId") String referencedPostId);
}
