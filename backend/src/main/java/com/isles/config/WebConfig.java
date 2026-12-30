package com.isles.config;

import com.isles.common.media.UploadStorage;
import com.isles.common.ratelimit.RateLimitInterceptor;
import com.isles.media.security.MediaViewerResolver;
import com.isles.media.security.SecureUploadResourceResolver;
import com.isles.media.service.MediaAccessService;
import com.isles.platform.penalty.PlatformMuteInterceptor;
import com.isles.platform.permission.PlatformPermissionInterceptor;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * Web 配置：{@code /uploads/**} 通过访问控制解析器提供（生产由 Nginx 反代到后端），
 * 并注册接口限流拦截器（docs/07 §7）。
 *
 * <p>上传目录不在 Web 根、文件名随机化，静态资源仅读。
 */
@Configuration
@RequiredArgsConstructor
public class WebConfig implements WebMvcConfigurer {

    private final UploadStorage storage;
    private final MediaAccessService mediaAccessService;
    private final MediaViewerResolver mediaViewerResolver;
    private final RateLimitInterceptor rateLimitInterceptor;
    private final PlatformPermissionInterceptor platformPermissionInterceptor;
    private final PlatformMuteInterceptor platformMuteInterceptor;

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        // 平台权限先于限流：无权限的请求不消耗配额；/admin/me 供任意登录用户判断是否展示后台入口
        registry.addInterceptor(platformPermissionInterceptor)
                .addPathPatterns("/api/v1/admin/**")
                .excludePathPatterns("/api/v1/admin/me")
                .order(0);
        // 全站禁言：只拦内容生产接口，未登录请求交给安全链返回 401
        registry.addInterceptor(platformMuteInterceptor)
                .addPathPatterns("/api/v1/**")
                .order(1);
        registry.addInterceptor(rateLimitInterceptor).addPathPatterns("/api/**").order(2);
    }

    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        // 磁盘文件优先；默认头像随应用分发。是否可读由 SecureUploadResourceResolver 按内容归属判断。
        registry.addResourceHandler("/uploads/**")
                .addResourceLocations(storage.root().toUri().toString(), "classpath:/media-defaults/")
                .setCachePeriod(0)
                // 关闭资源链缓存：同一 URL 对不同查看者可能权限不同，不能复用上一次解析结果。
                .resourceChain(false)
                .addResolver(new SecureUploadResourceResolver(mediaAccessService, mediaViewerResolver));
    }
}
