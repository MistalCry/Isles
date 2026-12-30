package com.isles.platform.penalty;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.util.List;

/**
 * 用户处罚数据访问。
 *
 * <p>「生效中」= {@code status='ACTIVE'} 且未到期；到期不依赖定时任务，查询条件直接排除过期记录。
 */
@Mapper
public interface UserPenaltyMapper extends BaseMapper<UserPenalty> {

    @Select("""
            SELECT * FROM user_penalties
            WHERE user_id = #{userId} AND type = #{type} AND status = 'ACTIVE'
              AND (end_at IS NULL OR end_at > UTC_TIMESTAMP(3))
            ORDER BY created_at DESC
            LIMIT 1
            """)
    UserPenalty selectActive(@Param("userId") String userId, @Param("type") String type);

    @Select("""
            SELECT COUNT(*) FROM user_penalties
            WHERE user_id = #{userId} AND type = #{type} AND status = 'ACTIVE'
              AND (end_at IS NULL OR end_at > UTC_TIMESTAMP(3))
            """)
    long countActive(@Param("userId") String userId, @Param("type") String type);

    // 仅恢复有到期封禁记录且无其他有效封禁的账号，保留历史手动停用。
    @Update("""
            <script>
            UPDATE users u SET status = 'ACTIVE', updated_at = UTC_TIMESTAMP(3)
            WHERE u.status = 'BANNED' AND u.deleted_at IS NULL
              <if test="userId != null">AND u.id = #{userId}</if>
              AND EXISTS (SELECT 1 FROM user_penalties p WHERE p.user_id = u.id AND p.type = 'BAN'
                          AND p.status = 'ACTIVE' AND p.end_at &lt;= #{cutoff})
              AND NOT EXISTS (SELECT 1 FROM user_penalties p WHERE p.user_id = u.id AND p.type = 'BAN'
                              AND p.status = 'ACTIVE' AND (p.end_at IS NULL OR p.end_at &gt; #{cutoff}))
            </script>
            """)
    int restoreExpiredBans(@Param("userId") String userId, @Param("cutoff") java.time.LocalDateTime cutoff);

    @Update("UPDATE user_penalties SET status = 'EXPIRED' WHERE status = 'ACTIVE' AND end_at <= #{cutoff}")
    int expireDue(@Param("cutoff") java.time.LocalDateTime cutoff);

    @Select("SELECT * FROM user_penalties WHERE user_id = #{userId} ORDER BY id DESC LIMIT #{limit}")
    List<UserPenalty> selectByUser(@Param("userId") String userId, @Param("limit") int limit);

    @Update("""
            UPDATE user_penalties
            SET status = 'REVOKED', revoked_by = #{operatorId}, revoked_at = UTC_TIMESTAMP(3)
            WHERE id = #{id} AND status = 'ACTIVE' AND (end_at IS NULL OR end_at > UTC_TIMESTAMP(3))
            """)
    int revoke(@Param("id") String id, @Param("operatorId") String operatorId);
}
