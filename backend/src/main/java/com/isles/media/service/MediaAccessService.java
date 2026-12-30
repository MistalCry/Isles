package com.isles.media.service;

import com.isles.channel.service.ChannelAccessService;
import com.isles.common.error.AppException;
import com.isles.common.error.ErrorCode;
import com.isles.media.entity.MediaFile;
import com.isles.media.mapper.MediaAccessMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * 附件访问控制：按附件当前所属内容判断，不把上传目录当成公开静态资源。
 *
 * <p>优先级：
 * <ol>
 *   <li>仍被帖子/评论/私信/AI 会话引用的附件，必须能访问其所属内容；</li>
 *   <li>否则若是头像、频道封面、应用图标、助手素材等公开素材，允许访问；</li>
 *   <li>否则只有上传者本人可以访问（用于上传后、发布前的预览）。</li>
 * </ol>
 * 公开素材判断放在受限引用之后，避免把私有附件改挂为头像/封面来绕过权限。
 */
@Service
@RequiredArgsConstructor
public class MediaAccessService {

    private final MediaAccessMapper mediaAccessMapper;
    private final ChannelAccessService accessService;

    public boolean canRead(String requestPath, String viewerId) {
        String path = normalize(requestPath);
        if (path == null) {
            return false;
        }
        // 随应用分发的默认头像，不属于用户上传目录。
        if (path.startsWith("default-")) {
            return true;
        }
        String url = "/uploads/" + path;
        MediaFile file = mediaAccessMapper.findByPath(url);
        if (file != null && !MediaFile.Status.ACTIVE.name().equals(file.getStatus())) {
            return false;
        }

        List<MediaAccessMapper.PostRef> postRefs = mediaAccessMapper.findPostRefs(url);
        List<MediaAccessMapper.PostRef> commentRefs = mediaAccessMapper.findCommentRefs(url);
        List<MediaAccessMapper.DmRef> dmRefs = mediaAccessMapper.findDmRefs(url);
        List<String> aiOwners = mediaAccessMapper.findAiOwners(url);
        boolean restricted = !postRefs.isEmpty() || !commentRefs.isEmpty()
                || !dmRefs.isEmpty() || !aiOwners.isEmpty();
        if (restricted) {
            if (canReadRestricted(postRefs, commentRefs, dmRefs, aiOwners, viewerId)) {
                return true;
            }
            // 内容已不可见（如频道解散、帖子删除）时，上传者仍可读取自己的文件；
            // 其他查看者仍按内容权限拒绝。
            return file != null && viewerId != null && viewerId.equals(file.getUploaderId());
        }
        if (mediaAccessMapper.isPublicAsset(url)) {
            return true;
        }
        return file != null && viewerId != null && viewerId.equals(file.getUploaderId());
    }

    private boolean canReadRestricted(List<MediaAccessMapper.PostRef> postRefs,
                                      List<MediaAccessMapper.PostRef> commentRefs,
                                      List<MediaAccessMapper.DmRef> dmRefs,
                                      List<String> aiOwners, String viewerId) {
        for (MediaAccessMapper.PostRef ref : postRefs) {
            if (canReadChannel(ref.channelId(), viewerId)) return true;
        }
        for (MediaAccessMapper.PostRef ref : commentRefs) {
            if (canReadChannel(ref.channelId(), viewerId)) return true;
        }
        if (viewerId == null) {
            return false;
        }
        for (MediaAccessMapper.DmRef ref : dmRefs) {
            if (viewerId.equals(ref.userLowId()) || viewerId.equals(ref.userHighId())) return true;
        }
        return aiOwners.contains(viewerId);
    }

    private boolean canReadChannel(String channelId, String viewerId) {
        try {
            accessService.requireVisibleChannel(channelId, viewerId);
            return true;
        } catch (AppException ex) {
            return false;
        }
    }

    /**
     * 新挂载的本地媒体必须由当前操作者上传；用于头像/封面等会变成公开素材的入口。
     * 外部 http(s) 地址与未修改的旧值不在此校验范围内。
     */
    public void assertOwnedUpload(String url, String actorId) {
        if (url == null || url.isBlank() || !url.startsWith("/uploads/")
                || url.startsWith("/uploads/default-")) {
            return;
        }
        MediaFile file = mediaAccessMapper.findByPath(url);
        if (file == null || !MediaFile.Status.ACTIVE.name().equals(file.getStatus())
                || actorId == null || !actorId.equals(file.getUploaderId())) {
            throw new AppException(ErrorCode.VALIDATION_ERROR, "只能使用本人上传的媒体");
        }
    }

    private String normalize(String requestPath) {
        if (requestPath == null || requestPath.isBlank() || requestPath.length() > 500) {
            return null;
        }
        String path = requestPath.startsWith("/") ? requestPath.substring(1) : requestPath;
        if (path.isBlank() || path.contains("..") || path.contains("\\")) {
            return null;
        }
        return path;
    }
}
