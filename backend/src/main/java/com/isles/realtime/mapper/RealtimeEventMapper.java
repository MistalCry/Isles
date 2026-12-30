package com.isles.realtime.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.isles.realtime.entity.RealtimeEventRow;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 实时事件日志访问。按用户 + seq 查询；seq 全局递增，客户端把它当作游标。
 */
@Mapper
public interface RealtimeEventMapper extends BaseMapper<RealtimeEventRow> {

    @Select("""
            SELECT * FROM realtime_events
            WHERE user_id = #{userId} AND seq > #{afterSeq}
            ORDER BY seq ASC
            LIMIT #{limit}
            """)
    List<RealtimeEventRow> selectAfter(@Param("userId") String userId,
                                       @Param("afterSeq") long afterSeq,
                                       @Param("limit") int limit);

    @Select("SELECT COALESCE(MAX(seq), 0) FROM realtime_events")
    long selectMaxSeq();

    @Select("SELECT COALESCE(MIN(seq), 0) FROM realtime_events")
    long selectMinSeq();

    @Delete("DELETE FROM realtime_events WHERE created_at < #{cutoff} LIMIT #{limit}")
    int deleteBefore(@Param("cutoff") LocalDateTime cutoff, @Param("limit") int limit);
}
