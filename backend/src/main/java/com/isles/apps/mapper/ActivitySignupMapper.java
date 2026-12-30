package com.isles.apps.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.isles.apps.entity.ActivitySignup;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * 活动报名数据访问（V10）。
 */
@Mapper
public interface ActivitySignupMapper extends BaseMapper<ActivitySignup> {

    record SignupSummary(String activityId, long goingCount, boolean signedUp) {
    }

    /** 只聚合当前页的有效报名。游客的 viewerId 为 null，CASE 总是返回 0。 */
    @Select("""
            <script>
            SELECT activity_id, COUNT(*) AS going_count,
                   MAX(CASE WHEN user_id = #{viewerId} THEN 1 ELSE 0 END) AS signed_up
            FROM activity_signups
            WHERE status = 'GOING' AND activity_id IN
              <foreach collection="ids" item="id" open="(" separator="," close=")">#{id}</foreach>
            GROUP BY activity_id
            </script>
            """)
    List<SignupSummary> summarize(@Param("ids") List<String> ids, @Param("viewerId") String viewerId);

    @Select("""
            SELECT * FROM activity_signups
            WHERE activity_id = #{activityId} AND status = 'GOING'
            ORDER BY created_at ASC
            """)
    List<ActivitySignup> selectGoing(@Param("activityId") String activityId);

    @Select("SELECT COUNT(*) FROM activity_signups WHERE activity_id = #{activityId} AND status = 'GOING'")
    long countGoing(@Param("activityId") String activityId);

    @Select("SELECT * FROM activity_signups WHERE activity_id = #{activityId} AND user_id = #{userId}")
    ActivitySignup selectByActivityAndUser(@Param("activityId") String activityId, @Param("userId") String userId);
}
