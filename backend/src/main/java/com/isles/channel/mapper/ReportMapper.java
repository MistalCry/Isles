package com.isles.channel.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.isles.manage.entity.Report;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * 举报数据访问：我的举报 / 频道待处理列表，ULID 游标分页。
 */
@Mapper
public interface ReportMapper extends BaseMapper<Report> {

    /** 列表和总数使用完全相同的可见性条件。楼中楼和顶层评论都按所属帖子判断板块。 */
    String REPORT_FILTER = """
            WHERE 1 = 1
            <if test="reporterId != null">
              AND reporter_id = #{reporterId}
              AND EXISTS (
                  SELECT 1 FROM channels c
                  WHERE c.id = reports.channel_id AND c.status = 'ACTIVE' AND c.deleted_at IS NULL
                    AND (c.type = 'PUBLIC' OR c.visibility = 'PUBLIC_VISIBLE' OR EXISTS (
                        SELECT 1 FROM channel_members m WHERE m.channel_id = c.id
                          AND m.user_id = #{reporterId} AND m.status IN ('ACTIVE', 'MUTED')
                    ))
              )
            </if>
            <if test="boardId != null">
              AND EXISTS (
                  SELECT 1 FROM posts p
                  WHERE p.channel_id = reports.channel_id AND p.board_id = #{boardId}
                    AND ((reports.target_type = 'POST' AND p.id = reports.target_id)
                      OR (reports.target_type = 'COMMENT' AND p.id = (
                          SELECT cm.post_id FROM comments cm WHERE cm.id = reports.target_id
                      )))
              )
            </if>
            <if test="channelId != null">AND channel_id = #{channelId}</if>
            <if test="status != null">AND status = #{status}</if>
            <if test="targetType != null">AND target_type = #{targetType}</if>
            """;

    @Select("SELECT * FROM reports WHERE id = #{id} FOR UPDATE")
    Report selectForReview(@Param("id") String id);

    @Select("""
            <script>
            SELECT * FROM reports
            """ + REPORT_FILTER + """
            <if test="cursorId != null">AND id &lt; #{cursorId}</if>
            ORDER BY id DESC
            LIMIT #{limit}
            </script>
            """)
    List<Report> selectPage(@Param("reporterId") String reporterId,
                            @Param("boardId") String boardId,
                            @Param("channelId") String channelId,
                            @Param("status") String status,
                            @Param("targetType") String targetType,
                            @Param("cursorId") String cursorId,
                            @Param("limit") int limit);

    /**
     * 举报管理 - 偏移分页（page/size）。
     */
    @Select("""
            <script>
            SELECT * FROM reports
            """ + REPORT_FILTER + """
            ORDER BY id DESC
            LIMIT #{limit} OFFSET #{offset}
            </script>
            """)
    List<Report> selectPageOffset(@Param("reporterId") String reporterId,
                                  @Param("boardId") String boardId,
                                  @Param("channelId") String channelId,
                                  @Param("status") String status,
                                  @Param("targetType") String targetType,
                                  @Param("offset") int offset,
                                  @Param("limit") int limit);

    @Select("""
            <script>
            SELECT COUNT(*) FROM reports
            """ + REPORT_FILTER + """
            </script>
            """)
    long countPage(@Param("reporterId") String reporterId,
                   @Param("boardId") String boardId,
                   @Param("channelId") String channelId,
                   @Param("status") String status,
                   @Param("targetType") String targetType);
}
