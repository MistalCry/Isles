package com.isles.media.security;

import com.isles.media.service.MediaAccessService;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.Resource;
import org.springframework.web.servlet.resource.ResourceResolver;
import org.springframework.web.servlet.resource.ResourceResolverChain;

import java.util.List;

/**
 * /uploads/** 的访问控制解析器：先校验附件归属，再由 Spring 资源链完成 MIME、ETag 与 Range 处理。
 * 无权限时返回 null，由资源处理器统一返回 404，避免泄露文件是否存在。
 */
@RequiredArgsConstructor
public class SecureUploadResourceResolver implements ResourceResolver {

    private final MediaAccessService accessService;
    private final MediaViewerResolver viewerResolver;

    @Override
    public Resource resolveResource(HttpServletRequest request, String requestPath,
                                    List<? extends Resource> locations, ResourceResolverChain chain) {
        if (requestPath == null || requestPath.isBlank()
                || requestPath.contains("..") || requestPath.contains("\\")) {
            return null;
        }
        String viewerId = viewerResolver.resolve(request);
        if (!accessService.canRead(requestPath, viewerId)) {
            return null;
        }
        return chain.resolveResource(request, requestPath, locations);
    }

    @Override
    public String resolveUrlPath(String resourcePath, List<? extends Resource> locations, ResourceResolverChain chain) {
        return chain.resolveUrlPath(resourcePath, locations);
    }
}
