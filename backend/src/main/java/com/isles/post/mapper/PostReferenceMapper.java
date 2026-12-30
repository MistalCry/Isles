package com.isles.post.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.isles.post.entity.PostReference;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * 帖子引用数据访问（V22）：只做一层批量查询，不递归展开引用。
 */
@Mapper
public interface PostReferenceMapper extends BaseMapper<PostReference> {

    @Select("""
            <script>
            SELECT * FROM post_references
            WHERE post_id IN
              <foreach item="pid" collection="postIds" open="(" separator="," close=")">#{pid}</foreach>
            ORDER BY post_id ASC, sort ASC, id ASC
            </script>
            """)
    List<PostReference> selectByPostIds(@Param("postIds") List<String> postIds);

    @Select("""
            SELECT * FROM post_references
            WHERE post_id = #{postId}
            ORDER BY sort ASC, id ASC
            """)
    List<PostReference> selectByPostId(@Param("postId") String postId);
}
