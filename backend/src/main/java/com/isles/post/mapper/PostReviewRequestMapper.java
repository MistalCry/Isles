package com.isles.post.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.isles.post.entity.PostReviewRequest;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 下架帖二次审核申请数据访问（V26）。
 */
@Mapper
public interface PostReviewRequestMapper extends BaseMapper<PostReviewRequest> {

    /** 某帖最近一轮申请（无则 null）。 */
    @Select("""
            SELECT * FROM post_review_requests
            WHERE post_id = #{postId}
            ORDER BY requested_at DESC, id DESC
            LIMIT 1
            """)
    PostReviewRequest selectLatestByPostId(@Param("postId") String postId);

    /** 批量取多帖各自最近一轮申请（我的帖子列表组装，避免 N+1）。 */
    @Select("""
            <script>
            SELECT r.* FROM post_review_requests r
            WHERE r.post_id IN
            <foreach collection="postIds" item="postId" open="(" separator="," close=")">#{postId}</foreach>
              AND r.id = (SELECT r2.id FROM post_review_requests r2
                          WHERE r2.post_id = r.post_id
                          ORDER BY r2.requested_at DESC, r2.id DESC LIMIT 1)
            </script>
            """)
    List<PostReviewRequest> selectLatestByPostIds(@Param("postIds") List<String> postIds);

    /** 审核决定落库：仅 PENDING 可决定，防并发重复处理。 */
    @Update("""
            UPDATE post_review_requests
            SET status = #{status}, reject_reason = #{rejectReason,jdbcType=VARCHAR},
                decided_at = #{decidedAt}, decided_by = #{decidedBy}
            WHERE id = #{id} AND status = 'PENDING'
            """)
    int decide(@Param("id") String id, @Param("status") String status,
               @Param("rejectReason") String rejectReason,
               @Param("decidedAt") LocalDateTime decidedAt, @Param("decidedBy") String decidedBy);

    /** 管理员直接恢复帖子时，待审申请一并失效。 */
    @Update("""
            UPDATE post_review_requests
            SET status = 'CANCELLED', decided_at = #{decidedAt}, decided_by = #{decidedBy}
            WHERE post_id = #{postId} AND status = 'PENDING'
            """)
    int cancelPendingByPostId(@Param("postId") String postId,
                              @Param("decidedAt") LocalDateTime decidedAt,
                              @Param("decidedBy") String decidedBy);
}
