package com.isles.media.service;

import com.isles.channel.entity.Channel;
import com.isles.channel.service.ChannelAccessService;
import com.isles.common.error.AppException;
import com.isles.common.error.ErrorCode;
import com.isles.media.entity.MediaFile;
import com.isles.media.mapper.MediaAccessMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class MediaAccessServiceTest {

    private MediaAccessMapper mapper;
    private ChannelAccessService accessService;
    private MediaAccessService service;

    @BeforeEach
    void setUp() {
        mapper = mock(MediaAccessMapper.class);
        accessService = mock(ChannelAccessService.class);
        service = new MediaAccessService(mapper, accessService);
        when(mapper.findPostRefs(org.mockito.ArgumentMatchers.anyString())).thenReturn(List.of());
        when(mapper.findCommentRefs(org.mockito.ArgumentMatchers.anyString())).thenReturn(List.of());
        when(mapper.findDmRefs(org.mockito.ArgumentMatchers.anyString())).thenReturn(List.of());
        when(mapper.findAiOwners(org.mockito.ArgumentMatchers.anyString())).thenReturn(List.of());
        when(mapper.isPublicAsset(org.mockito.ArgumentMatchers.anyString())).thenReturn(false);
    }

    @Test
    void public_asset_is_readable_by_guest() {
        when(mapper.findByPath("/uploads/2026/12/avatar.png")).thenReturn(file("u1", "ACTIVE"));
        when(mapper.isPublicAsset("/uploads/2026/12/avatar.png")).thenReturn(true);

        assertThat(service.canRead("2026/12/avatar.png", null)).isTrue();
    }

    @Test
    void post_attachment_requires_channel_visibility() {
        String url = "/uploads/2026/12/post.png";
        when(mapper.findByPath(url)).thenReturn(file("u1", "ACTIVE"));
        when(mapper.findPostRefs(url)).thenReturn(List.of(new MediaAccessMapper.PostRef("p1", "c1")));
        when(accessService.requireVisibleChannel("c1", "member")).thenReturn(new Channel());
        when(accessService.requireVisibleChannel("c1", null))
                .thenThrow(new AppException(ErrorCode.CHANNEL_NOT_FOUND));

        assertThat(service.canRead("2026/12/post.png", "member")).isTrue();
        assertThat(service.canRead("2026/12/post.png", null)).isFalse();
    }

    @Test
    void comment_attachment_requires_channel_visibility() {
        String url = "/uploads/2026/12/comment.png";
        when(mapper.findByPath(url)).thenReturn(file("u1", "ACTIVE"));
        when(mapper.findCommentRefs(url)).thenReturn(List.of(new MediaAccessMapper.PostRef("p1", "c1")));
        when(accessService.requireVisibleChannel("c1", "member")).thenReturn(new Channel());
        when(accessService.requireVisibleChannel("c1", "outsider"))
                .thenThrow(new AppException(ErrorCode.CHANNEL_NOT_FOUND));

        assertThat(service.canRead("2026/12/comment.png", "member")).isTrue();
        assertThat(service.canRead("2026/12/comment.png", "outsider")).isFalse();
    }

    @Test
    void dm_attachment_is_readable_only_by_participants() {
        String url = "/uploads/2026/12/dm.png";
        when(mapper.findByPath(url)).thenReturn(file("u1", "ACTIVE"));
        when(mapper.findDmRefs(url)).thenReturn(List.of(new MediaAccessMapper.DmRef("u1", "u2")));

        assertThat(service.canRead("2026/12/dm.png", "u1")).isTrue();
        assertThat(service.canRead("2026/12/dm.png", "u2")).isTrue();
        assertThat(service.canRead("2026/12/dm.png", "u3")).isFalse();
        assertThat(service.canRead("2026/12/dm.png", null)).isFalse();
    }

    @Test
    void ai_attachment_is_readable_only_by_conversation_owner() {
        String url = "/uploads/2026/12/ai.png";
        when(mapper.findByPath(url)).thenReturn(file("u1", "ACTIVE"));
        when(mapper.findAiOwners(url)).thenReturn(List.of("u1"));

        assertThat(service.canRead("2026/12/ai.png", "u1")).isTrue();
        assertThat(service.canRead("2026/12/ai.png", "u2")).isFalse();
    }

    @Test
    void unreferenced_upload_is_readable_only_by_uploader() {
        String url = "/uploads/2026/12/new.png";
        when(mapper.findByPath(url)).thenReturn(file("u1", "ACTIVE"));

        assertThat(service.canRead("2026/12/new.png", "u1")).isTrue();
        assertThat(service.canRead("2026/12/new.png", "u2")).isFalse();
        assertThat(service.canRead("2026/12/new.png", null)).isFalse();
    }

    @Test
    void public_asset_does_not_override_a_restricted_reference() {
        String url = "/uploads/2026/12/private.png";
        when(mapper.findByPath(url)).thenReturn(file("u1", "ACTIVE"));
        when(mapper.findPostRefs(url)).thenReturn(List.of(new MediaAccessMapper.PostRef("p1", "private-channel")));
        when(mapper.isPublicAsset(url)).thenReturn(true);
        when(accessService.requireVisibleChannel("private-channel", null))
                .thenThrow(new AppException(ErrorCode.CHANNEL_NOT_FOUND));
        when(accessService.requireVisibleChannel("private-channel", "u1")).thenReturn(new Channel());

        assertThat(service.canRead("2026/12/private.png", null)).isFalse();
        assertThat(service.canRead("2026/12/private.png", "u1")).isTrue();
    }

    @Test
    void deleted_media_and_traversal_are_denied() {
        when(mapper.findByPath("/uploads/2026/12/deleted.png")).thenReturn(file("u1", "DELETED"));

        assertThat(service.canRead("2026/12/deleted.png", "u1")).isFalse();
        assertThat(service.canRead("../secret", "u1")).isFalse();
        assertThat(service.canRead("2026/12/..\\secret", "u1")).isFalse();
        assertThat(service.canRead("default-avatar.png", null)).isTrue();
    }

    @Test
    void uploader_can_still_read_own_file_after_content_becomes_invisible() {
        String url = "/uploads/2026/12/dissolved.png";
        when(mapper.findByPath(url)).thenReturn(file("u1", "ACTIVE"));
        when(mapper.findPostRefs(url)).thenReturn(List.of(new MediaAccessMapper.PostRef("p1", "dissolved-channel")));
        when(accessService.requireVisibleChannel("dissolved-channel", "u1"))
                .thenThrow(new AppException(ErrorCode.CHANNEL_NOT_FOUND));
        when(accessService.requireVisibleChannel("dissolved-channel", "u2"))
                .thenThrow(new AppException(ErrorCode.CHANNEL_NOT_FOUND));
        when(accessService.requireVisibleChannel("dissolved-channel", null))
                .thenThrow(new AppException(ErrorCode.CHANNEL_NOT_FOUND));

        assertThat(service.canRead("2026/12/dissolved.png", "u1")).isTrue();
        assertThat(service.canRead("2026/12/dissolved.png", "u2")).isFalse();
        assertThat(service.canRead("2026/12/dissolved.png", null)).isFalse();
    }

    @Test
    void only_owner_can_attach_local_upload_to_public_asset() {
        when(mapper.findByPath("/uploads/2026/12/avatar.png")).thenReturn(file("u1", "ACTIVE"));

        service.assertOwnedUpload("/uploads/2026/12/avatar.png", "u1");
        service.assertOwnedUpload("https://example.org/avatar.png", "u2");
        assertThatThrownBy(() -> service.assertOwnedUpload("/uploads/2026/12/avatar.png", "u2"))
                .isInstanceOf(AppException.class);
    }

    private MediaFile file(String uploaderId, String status) {
        MediaFile file = new MediaFile();
        file.setId("m1");
        file.setUploaderId(uploaderId);
        file.setStatus(status);
        return file;
    }
}
