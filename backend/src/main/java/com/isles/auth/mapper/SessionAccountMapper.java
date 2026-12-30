package com.isles.auth.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/** 令牌签发后仍可能发生停用或封禁。仅查主键和状态，不加载完整账号。 */
@Mapper
public interface SessionAccountMapper {

    @Select("SELECT EXISTS(SELECT 1 FROM users WHERE id = #{id} AND deleted_at IS NULL AND status = 'ACTIVE')")
    boolean isActive(@Param("id") String id);

    // 关房会先清座位和登记，再发送最终状态。只对仍在频道的用户放行这条状态，不再放行信令。
    @Select("""
            SELECT EXISTS (
                SELECT 1 FROM voice_rooms r
                JOIN channels c ON c.id = r.channel_id AND c.status = 'ACTIVE' AND c.deleted_at IS NULL
                JOIN channel_members m ON m.channel_id = c.id AND m.user_id = #{id} AND m.status IN ('ACTIVE', 'MUTED')
                JOIN users u ON u.id = m.user_id AND u.status = 'ACTIVE' AND u.deleted_at IS NULL
                WHERE r.id = #{room} AND (
                    (r.status = 'OPEN' AND (#{present} OR EXISTS (
                        SELECT 1 FROM voice_room_seats s WHERE s.room_id = r.id AND s.user_id = m.user_id)))
                    OR (r.status = 'CLOSED' AND #{state})
                )
            )
            """)
    boolean canReceiveVoice(@Param("id") String id, @Param("room") String room,
                            @Param("present") boolean present, @Param("state") boolean state);
}
