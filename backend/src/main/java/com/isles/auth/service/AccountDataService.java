package com.isles.auth.service;

import com.isles.auth.mapper.RefreshTokenMapper;
import com.isles.common.error.AppException;
import com.isles.common.error.ErrorCode;
import com.isles.common.id.UlidGenerator;
import com.isles.common.json.JsonSupport;
import com.isles.platform.permission.PlatformAdminService;
import com.isles.user.entity.User;
import com.isles.user.service.UserService;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.IOException;
import java.io.Writer;
import java.util.Map;

/** 账号隐私操作只接受当前登录者的 ID，并再次验证密码。 */
@Service
@RequiredArgsConstructor
public class AccountDataService {
    private final UserService users;
    private final PlatformAdminService admins;
    private final PasswordEncoder passwords;
    private final RefreshTokenMapper refreshTokens;
    private final JdbcTemplate db;
    private final JsonSupport json;

    private User verify(String id, String password) {
        User user = users.requireActiveById(id);
        if (!passwords.matches(password, user.getPasswordHash())) {
            throw new AppException(ErrorCode.VALIDATION_ERROR, "当前密码不正确");
        }
        return user;
    }

    /** 每次只取一页，字段显式列举。私信不包含他人发送的内容或分享卡片快照。 */
    public void export(String id, String password, Writer out) throws IOException {
        User user = verify(id, password);
        line(out, "profile", users.toResponse(user));
        rows(out, id, "post", """
                SELECT id, channel_id, title, content, content_format, cover_url, created_at FROM posts
                WHERE author_id = ? AND deleted_at IS NULL AND id > ? ORDER BY id LIMIT 50
                """);
        rows(out, id, "comment", """
                SELECT id, post_id, content, media, created_at FROM comments
                WHERE author_id = ? AND deleted_at IS NULL AND id > ? ORDER BY id LIMIT 50
                """);
        rows(out, id, "sentMessage", """
                SELECT id, conversation_id, type, content, CASE WHEN type = 'IMAGE' THEN payload END AS image,
                       created_at FROM dm_messages WHERE sender_id = ? AND id > ? ORDER BY id LIMIT 50
                """);
        out.flush();
    }

    private void rows(Writer out, String userId, String kind, String sql) throws IOException {
        String cursor = "";
        while (true) {
            var page = db.queryForList(sql, userId, cursor);
            if (page.isEmpty()) return;
            for (var row : page) line(out, kind, row);
            cursor = (String) page.get(page.size() - 1).get("id");
        }
    }

    private void line(Writer out, String kind, Object data) throws IOException {
        out.write(json.toJson(Map.of("kind", kind, "data", data)));
        out.write('\n');
    }

    /** 保留用户主键与历史内容的关联，清除凭据、个人资料及有效会话。 */
    @Transactional
    public void close(String id, String password) {
        User user = verify(id, password);
        if (admins.resolveRole(id) != null || Boolean.TRUE.equals(user.getIsAgent())) {
            throw new AppException(ErrorCode.BUSINESS_RULE_VIOLATION, "请先撤销管理员权限，代理账号由平台管理");
        }
        int changed = db.update("""
                UPDATE users u
                SET username = ?, nickname = '已注销用户', password_hash = '!', avatar_url = NULL,
                    signature = NULL, gender = 'UNKNOWN', region = NULL, status = 'DISABLED',
                    deleted_at = UTC_TIMESTAMP(3), updated_at = UTC_TIMESTAMP(3)
                WHERE u.id = ? AND u.deleted_at IS NULL AND u.status = 'ACTIVE'
                  AND u.platform_role = 'USER' AND u.is_agent = 0
                  AND NOT EXISTS (SELECT 1 FROM platform_admin_grants g WHERE g.user_id = u.id
                                  AND (g.expires_at IS NULL OR g.expires_at > UTC_TIMESTAMP(3)))
                  AND NOT EXISTS (SELECT 1 FROM channels c WHERE c.owner_id = u.id AND c.status <> 'DISSOLVED')
                  AND NOT EXISTS (SELECT 1 FROM channel_members m JOIN channels c ON c.id = m.channel_id
                                  WHERE m.user_id = u.id AND m.status IN ('ACTIVE','MUTED') AND c.status = 'ACTIVE')
                """, "gone_" + UlidGenerator.generate(), id);
        if (changed != 1) {
            throw new AppException(ErrorCode.BUSINESS_RULE_VIOLATION, "请先退出频道、处理名下频道并撤销管理授权");
        }
        refreshTokens.revokeAllActiveByUser(id);
        db.update("DELETE FROM search_history WHERE user_id = ?", id);
        db.update("DELETE FROM friend_relations WHERE user_id = ? OR target_user_id = ?", id, id);
        db.update("UPDATE join_requests SET status = 'REJECTED' WHERE user_id = ? AND status = 'PENDING'", id);
        db.update("UPDATE channel_invites SET revoked_at = UTC_TIMESTAMP(3) WHERE created_by = ? AND revoked_at IS NULL", id);
    }
}
