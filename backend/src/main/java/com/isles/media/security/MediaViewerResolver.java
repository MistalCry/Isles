package com.isles.media.security;

import com.isles.auth.mapper.SessionAccountMapper;
import com.isles.auth.service.JwtService;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.stereotype.Component;

/**
 * 媒体请求的查看者解析：优先 Bearer（API/测试），其次只对 /uploads 生效的 HttpOnly media_token Cookie。
 */
@Component
@RequiredArgsConstructor
public class MediaViewerResolver {

    public static final String MEDIA_COOKIE = "media_token";

    private final JwtService jwtService;
    private final SessionAccountMapper accounts;

    public String resolve(HttpServletRequest request) {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.isAuthenticated() && auth.getPrincipal() instanceof String userId
                && accounts.isActive(userId)) {
            return userId;
        }
        Cookie[] cookies = request.getCookies();
        if (cookies == null) {
            return null;
        }
        for (Cookie cookie : cookies) {
            if (!MEDIA_COOKIE.equals(cookie.getName()) || cookie.getValue() == null || cookie.getValue().isBlank()) {
                continue;
            }
            try {
                String userId = jwtService.parseMediaUserId(cookie.getValue());
                if (accounts.isActive(userId)) {
                    return userId;
                }
            } catch (JwtException ignored) {
                // 过期/伪造 Cookie 按游客处理，公开素材仍可读，受限素材返回 404。
            }
        }
        return null;
    }
}
