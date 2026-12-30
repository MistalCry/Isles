package com.isles.post.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.isles.common.error.AppException;
import com.isles.common.error.ErrorCode;
import com.isles.common.id.UlidGenerator;
import com.isles.common.time.ClockTimes;
import com.isles.platform.permission.PlatformAdminService;
import com.isles.post.dto.PostEditHistoryResponse;
import com.isles.post.entity.Post;
import com.isles.post.entity.PostEditHistory;
import com.isles.post.mapper.PostEditHistoryMapper;
import com.isles.post.mapper.PostMapper;
import com.isles.user.entity.User;
import com.isles.user.mapper.UserMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 帖子编辑历史快照（V25）：写入编辑前版本 + 作者/管理员查询。
 *
 * <p>写入由 {@link PostService} 在作者编辑与 AI 跟进回填的同一事务内调用：
 * 编辑前先捕获旧标题/正文/版本，条件更新（乐观锁）成功后落快照，
 * 编辑失败回滚时快照不残留，也不会让唯一键阻塞掩盖版本冲突。
 *
 * <p>只改引用/媒体/封面不动标题正文时不存快照（那些变更不改变读者看到的文字内容，
 * 且引用变更本身在审计日志有记录）。
 */
@Service
@RequiredArgsConstructor
public class PostEditHistoryService {

    /** 每帖最多保留的快照数：足够覆盖长线事件 14 天多次回填 + 作者多次编辑，又不无限堆积。 */
    static final int MAX_HISTORY_PER_POST = 50;

    private final PostEditHistoryMapper historyMapper;
    private final PostMapper postMapper;
    private final UserMapper userMapper;
    private final PlatformAdminService platformAdminService;

    /**
     * 保存一条编辑前快照并清理超出上限的最旧快照。必须在编辑事务内调用。
     *
     * @param post           编辑前的帖子状态（标题/正文/格式/版本号均为旧值）
     * @param editorUserId   编辑者（作者本人或 AI 代理账号）
     * @param editType       编辑类型
     * @param now            本次编辑时间（UTC）
     */
    public void recordSnapshot(Post post, String editorUserId, PostEditHistory.EditType editType,
                               LocalDateTime now) {
        PostEditHistory history = new PostEditHistory();
        history.setId(UlidGenerator.generate());
        history.setPostId(post.getId());
        history.setVersion(post.getContentVersion() == null ? 0 : post.getContentVersion());
        history.setEditorUserId(editorUserId);
        history.setEditType(editType.name());
        history.setTitle(post.getTitle());
        history.setContent(post.getContent());
        history.setContentFormat(post.getContentFormat() == null
                ? Post.ContentFormat.PLAIN.name() : post.getContentFormat());
        history.setCreatedAt(now);
        historyMapper.insert(history);
        pruneOverflow(post.getId());
    }

    /** 超出上限时删除最旧快照（只查 id 列，避免把正文大字段全载入内存）。 */
    private void pruneOverflow(String postId) {
        List<PostEditHistory> rows = historyMapper.selectList(Wrappers.<PostEditHistory>lambdaQuery()
                .select(PostEditHistory::getId)
                .eq(PostEditHistory::getPostId, postId)
                .orderByDesc(PostEditHistory::getVersion));
        if (rows.size() > MAX_HISTORY_PER_POST) {
            List<String> overflowIds = rows.subList(MAX_HISTORY_PER_POST, rows.size()).stream()
                    .map(PostEditHistory::getId)
                    .toList();
            historyMapper.deleteBatchIds(overflowIds);
        }
    }

    /**
     * 查询编辑历史（按编辑前版本号倒序）。
     *
     * <p>权限：仅帖子作者本人或平台管理员；其他人（含未登录）统一按
     * {@link ErrorCode#POST_NOT_FOUND} 返回 404，与项目「不存在或不可见」语义一致，
     * 不泄露帖子是否存在。作者/管理员即使帖子已下架/软删除也可查看（治理需要）。
     */
    public List<PostEditHistoryResponse> listHistory(String postId, String viewerId) {
        Post post = postMapper.selectById(postId);
        if (post == null) {
            throw new AppException(ErrorCode.POST_NOT_FOUND);
        }
        boolean author = viewerId != null && viewerId.equals(post.getAuthorId());
        if (!author && platformAdminService.resolveRole(viewerId) == null) {
            throw new AppException(ErrorCode.POST_NOT_FOUND);
        }
        List<PostEditHistory> rows = historyMapper.selectByPostId(postId);
        if (rows.isEmpty()) {
            return List.of();
        }
        Set<String> editorIds = rows.stream().map(PostEditHistory::getEditorUserId).collect(Collectors.toSet());
        Map<String, User> editors = userMapper.selectBatchIds(editorIds).stream()
                .collect(Collectors.toMap(User::getId, Function.identity()));
        return rows.stream()
                .map(row -> new PostEditHistoryResponse(
                        row.getVersion() == null ? 0 : row.getVersion(),
                        editorName(editors.get(row.getEditorUserId())),
                        row.getEditType(),
                        ClockTimes.toInstant(row.getCreatedAt()),
                        row.getTitle(),
                        row.getContent(),
                        row.getContentFormat() == null
                                ? Post.ContentFormat.PLAIN.name() : row.getContentFormat()))
                .toList();
    }

    private String editorName(User editor) {
        if (editor == null) {
            return null;
        }
        return editor.getNickname() == null || editor.getNickname().isBlank()
                ? editor.getUsername() : editor.getNickname();
    }
}
