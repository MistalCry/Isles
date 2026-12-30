package com.isles.ai.service;

import com.isles.common.media.UploadStorage;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class AiImageResolverTest {
    @Test
    void should_skip_invalid_local_paths_and_keep_other_images(@TempDir Path temporary) throws Exception {
        var storage = new UploadStorage(temporary.resolve("uploads").toString());
        var resolver = new AiImageResolver(storage);
        Files.write(temporary.resolve("outside.png"), new byte[]{1});
        Files.write(storage.root().resolve("valid.png"), new byte[]{2});
        var images = resolver.resolveAll(List.of("/uploads/\0.png", "/uploads/../outside.png",
                "/uploads/valid.png", "/uploads/missing.png"));
        assertThat(images).containsExactly("data:image/png;base64,Ag==");
    }
}
