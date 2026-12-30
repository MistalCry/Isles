package com.isles.post.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.isles.post.entity.PostEditHistory;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * 帖子编辑历史快照数据访问（V25）。
 */
@Mapper
public interface PostEditHistoryMapper extends BaseMapper<PostEditHistory> {

    /** 按编辑前版本号倒序（最新快照在前）。 */
    @Select("""
            SELECT * FROM post_edit_history
            WHERE post_id = #{postId}
            ORDER BY version DESC
            """)
    List<PostEditHistory> selectByPostId(@Param("postId") String postId);
}
