package com.isles.media.service;

import com.isles.common.error.AppException;
import com.isles.common.error.ErrorCode;
import com.isles.common.media.UploadStorage;
import com.isles.media.dto.MediaUploadResponse;
import com.isles.media.entity.MediaFile;
import com.isles.media.mapper.MediaFileMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 媒体类型识别与降级测试（docs/07 §5）。
 *
 * <p>覆盖：新增的 avif/bmp/heic/heif/mov/m4v 白名单、ISO BMFF brand 区分、
 * 以及 ffmpeg 不可用时图片上传「原图直出 + 尺寸未知」不报 500。
 */
class MediaServiceTest {

    @TempDir
    Path uploadDir;

    private MediaFileMapper mediaFileMapper;
    private MediaService mediaService;

    @BeforeEach
    void setUp() {
        mediaFileMapper = mock(MediaFileMapper.class);
        when(mediaFileMapper.insert(org.mockito.ArgumentMatchers.<MediaFile>any())).thenReturn(1);
        // 故意指向不存在的可执行文件：模拟「服务器没有 ffmpeg」
        mediaService = new MediaService(mediaFileMapper, new UploadStorage(uploadDir.toString()), "isles-no-such-ffmpeg");
    }

    @Test
    void deletion_is_owner_only_and_refuses_existing_references_or_ambiguous_paths() {
        var file = ownedFile();
        var id = file.getId();
        when(mediaFileMapper.lockOwned(id, "u1")).thenReturn(file);
        assertThatThrownBy(() -> mediaService.deleteUnused(id, "other"))
                .isInstanceOfSatisfying(AppException.class, ex ->
                        assertThat(ex.getErrorCode()).isEqualTo(ErrorCode.RESOURCE_NOT_FOUND));
        when(mediaFileMapper.hasReferences(id)).thenReturn(true);
        assertThatThrownBy(() -> mediaService.deleteUnused(id, "u1"))
                .isInstanceOfSatisfying(AppException.class, ex ->
                        assertThat(ex.getErrorCode()).isEqualTo(ErrorCode.CONFLICT));
        when(mediaFileMapper.hasReferences(id)).thenReturn(false);
        file.setStoragePath("../other.jpg");
        assertThatThrownBy(() -> mediaService.deleteUnused(id, "u1"))
                .isInstanceOfSatisfying(AppException.class, ex ->
                        assertThat(ex.getErrorCode()).isEqualTo(ErrorCode.CONFLICT));
        verify(mediaFileMapper, never()).markDeleted(id, "u1");
    }

    @Test
    void deletion_cleans_only_generated_files_after_commit_and_is_retryable() throws Exception {
        var file = ownedFile();
        var id = file.getId();
        var original = uploadDir.resolve(file.getStoragePath());
        Files.createDirectories(original.getParent());
        Files.createFile(original);
        var thumb = Files.createFile(original.resolveSibling(id + "_thumb.jpg"));
        var other = Files.createFile(original.resolveSibling("unrelated.jpg"));
        when(mediaFileMapper.lockOwned(id, "u1")).thenReturn(file);
        when(mediaFileMapper.markDeleted(id, "u1")).thenReturn(1);
        TransactionSynchronizationManager.initSynchronization();
        try {
            mediaService.deleteUnused(id, "u1");
            var sync = TransactionSynchronizationManager.getSynchronizations().get(0);
            sync.afterCompletion(TransactionSynchronization.STATUS_ROLLED_BACK);
            assertThat(original).exists();
            assertThat(thumb).exists();
        } finally {
            TransactionSynchronizationManager.clearSynchronization();
        }
        for (int attempt = 0; attempt < 2; attempt++) {
            TransactionSynchronizationManager.initSynchronization();
            try {
                mediaService.deleteUnused(id, "u1");
                TransactionSynchronizationManager.getSynchronizations().get(0).afterCommit();
                assertThat(original).doesNotExist();
                assertThat(thumb).doesNotExist();
                assertThat(other).exists();
                file.setStatus(MediaFile.Status.DELETED.name());
            } finally {
                TransactionSynchronizationManager.clearSynchronization();
            }
        }
    }

    private MediaFile ownedFile() {
        var file = new MediaFile();
        file.setId(com.isles.common.id.UlidGenerator.generate());
        file.setUploaderId("u1");
        file.setStatus(MediaFile.Status.ACTIVE.name());
        file.setStoragePath("2026/12/" + file.getId() + ".jpg");
        file.setUrl("/uploads/" + file.getStoragePath());
        return file;
    }

    @Test
    void should_reject_concatenated_configuration_without_printing_it() {
        String wrongPath = uploadDir.resolve("uploadsAI_API_KEY_SECRET=sample-secret").toString();
        assertThatThrownBy(() -> new UploadStorage(wrongPath))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("UPLOAD_DIR").hasMessageNotContaining("sample-secret");
        assertThat(Path.of(wrongPath)).doesNotExist();
    }

    @Test
    void should_not_leave_orphaned_files_on_insert_failure() throws Exception {
        when(mediaFileMapper.insert(org.mockito.ArgumentMatchers.<MediaFile>any()))
                .thenThrow(new IllegalStateException("insert failed"));
        var file = new MockMultipartFile("file", "avatar.png", "image/png",
                new byte[] {(byte) 137, 'P', 'N', 'G', 13, 10, 26, 10});
        assertThatThrownBy(() -> mediaService.upload(file, "image", "u1")).hasMessage("insert failed");
        try (var paths = Files.walk(uploadDir)) {
            assertThat(paths.filter(Files::isRegularFile)).isEmpty();
        }
    }

    @Test
    void should_reject_truncated_or_unknown_signatures_without_throwing() {
        assertThat(MediaService.detectMime(bytes('G', 'I', 'F'))).isNull();
        assertThat(MediaService.detectMime(bytes('G', 'I', 'F', '8', '8', 'a'))).isNull();
        assertThat(MediaService.detectMime(bytes(0x89, 'P', 'N', 'G', 0, 0, 0, 0))).isNull();
        assertThat(MediaService.detectMime(ftyp("zzzz"))).isNull();
    }

    @Test
    void should_cross_check_declared_mime_against_the_file_signature() {
        for (String declared : java.util.List.of("image/png", "video/mp4")) {
            var file = new MockMultipartFile("file", "a.bmp", declared, tinyBmp());
            assertThatThrownBy(() -> mediaService.upload(file, "image", "u1"))
                    .isInstanceOfSatisfying(AppException.class, ex ->
                            assertThat(ex.getErrorCode()).isEqualTo(ErrorCode.MEDIA_INVALID_TYPE));
        }
        var file = new MockMultipartFile("file", "a.bmp", "IMAGE/BMP; charset=binary", tinyBmp());
        assertThat(mediaService.upload(file, "image", "u1").url()).endsWith(".bmp");
    }

    @Test
    void should_detect_browser_native_image_formats() {
        assertThat(MediaService.detectMime(bytes(0xFF, 0xD8, 0xFF, 0xE0))).isEqualTo("image/jpeg");
        assertThat(MediaService.detectMime(bytes(0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A)))
                .isEqualTo("image/png");
        assertThat(MediaService.detectMime("GIF89a".getBytes(StandardCharsets.US_ASCII))).isEqualTo("image/gif");
        assertThat(MediaService.detectMime(bytes('B', 'M', 0x36, 0x00, 0x00, 0x00))).isEqualTo("image/bmp");
        assertThat(MediaService.detectMime(webp())).isEqualTo("image/webp");
        assertThat(MediaService.detectMime(ftyp("avif"))).isEqualTo("image/avif");
        assertThat(MediaService.detectMime(ftyp("avis"))).isEqualTo("image/avif");
        assertThat(MediaService.detectMime(ftyp("heic"))).isEqualTo("image/heic");
        assertThat(MediaService.detectMime(ftyp("mif1", "heic"))).isEqualTo("image/heic");
        assertThat(MediaService.detectMime(ftyp("mif1"))).isEqualTo("image/heif");
    }

    @Test
    void should_detect_video_formats_including_quicktime_and_m4v() {
        assertThat(MediaService.detectMime(ftyp("isom", "mp42"))).isEqualTo("video/mp4");
        assertThat(MediaService.detectMime(ftyp("qt  "))).isEqualTo("video/quicktime");
        assertThat(MediaService.detectMime(ftyp("M4V "))).isEqualTo("video/x-m4v");
        assertThat(MediaService.detectMime(bytes(0x1A, 0x45, 0xDF, 0xA3, 0x93, 0x42, 0x82, 0x88)))
                .isEqualTo("video/webm");
    }

    @Test
    void should_accept_avif_and_degrade_to_original_when_ffmpeg_missing() {
        // 只有 ftyp 头，没有可解码的图像数据：ImageIO 与 ffmpeg 都会失败
        MockMultipartFile file = new MockMultipartFile("file", "a.avif", "image/avif", ftyp("avif"));

        MediaUploadResponse response = mediaService.upload(file, "image", "user-1");

        assertThat(response.mediaType()).isEqualTo("IMAGE");
        assertThat(response.url()).startsWith("/uploads/").endsWith(".avif");
        // 降级：无缩略图、尺寸未知，但上传成功（不是 500）
        assertThat(response.thumbUrl()).isNull();
        assertThat(response.width()).isNull();
        assertThat(response.height()).isNull();
    }

    @Test
    void should_accept_bmp_and_generate_thumbnail() throws Exception {
        MockMultipartFile file = new MockMultipartFile("file", "a.bmp", "image/bmp", tinyBmp());

        MediaUploadResponse response = mediaService.upload(file, "image", "user-1");

        assertThat(response.mediaType()).isEqualTo("IMAGE");
        assertThat(response.url()).endsWith(".bmp");
        assertThat(response.width()).isEqualTo(1);
        assertThat(response.height()).isEqualTo(1);
        assertThat(response.thumbUrl()).isNotNull();
    }

    @Test
    void should_reject_mov_declared_as_image() {
        MockMultipartFile file = new MockMultipartFile("file", "a.mov", "video/quicktime", ftyp("qt  "));

        assertThatThrownBy(() -> mediaService.upload(file, "image", "user-1"))
                .isInstanceOf(AppException.class)
                .satisfies(ex -> assertThat(((AppException) ex).getErrorCode())
                        .isEqualTo(ErrorCode.MEDIA_INVALID_TYPE));
    }

    @Test
    void should_reject_unknown_binary() {
        MockMultipartFile file = new MockMultipartFile("file", "a.bin", "image/png",
                "not-an-image-at-all".getBytes(StandardCharsets.US_ASCII));

        assertThatThrownBy(() -> mediaService.upload(file, "image", "user-1"))
                .isInstanceOf(AppException.class)
                .satisfies(ex -> assertThat(((AppException) ex).getErrorCode())
                        .isEqualTo(ErrorCode.MEDIA_INVALID_TYPE));
    }

    // ------------------------------------------------------------------
    // 构造文件头
    // ------------------------------------------------------------------

    private static byte[] bytes(int... values) {
        byte[] result = new byte[values.length];
        for (int i = 0; i < values.length; i++) {
            result[i] = (byte) values[i];
        }
        return result;
    }

    /** ISO BMFF：4 字节 box 长度 + 'ftyp' + major brand + 4 字节版本 + compatible brands */
    private static byte[] ftyp(String majorBrand, String... compatibleBrands) {
        StringBuilder builder = new StringBuilder("0000ftyp").append(majorBrand).append("0000");
        for (String brand : compatibleBrands) {
            builder.append(brand);
        }
        return builder.toString().getBytes(StandardCharsets.ISO_8859_1);
    }

    private static byte[] webp() {
        return "RIFF0000WEBPVP8 ".getBytes(StandardCharsets.ISO_8859_1);
    }

    /** 1x1 24 位 BMP（BMP 头 + 像素数据）。 */
    private static byte[] tinyBmp() {
        int fileSize = 54 + 4;
        byte[] bmp = new byte[fileSize];
        bmp[0] = 'B';
        bmp[1] = 'M';
        writeInt(bmp, 2, fileSize);
        writeInt(bmp, 10, 54);
        writeInt(bmp, 14, 40);
        writeInt(bmp, 18, 1);
        writeInt(bmp, 22, 1);
        bmp[26] = 1;
        bmp[28] = 24;
        writeInt(bmp, 34, 4);
        return bmp;
    }

    private static void writeInt(byte[] target, int offset, int value) {
        target[offset] = (byte) (value & 0xFF);
        target[offset + 1] = (byte) ((value >> 8) & 0xFF);
        target[offset + 2] = (byte) ((value >> 16) & 0xFF);
        target[offset + 3] = (byte) ((value >> 24) & 0xFF);
    }
}
