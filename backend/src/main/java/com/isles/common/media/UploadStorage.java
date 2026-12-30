package com.isles.common.media;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.regex.Pattern;

/** 上传、静态访问和模型读图必须指向同一目录。 */
@Component
public final class UploadStorage {

    private static final Pattern MERGED_VARIABLE = Pattern.compile("[A-Z][A-Z0-9]*_[A-Z0-9_]+=");
    private final Path root;

    public UploadStorage(@Value("${app.upload-dir:./uploads}") String configured) {
        // 配置文件缺少换行时可能拼入下一项的值。在建目录和打印路径之前拒绝，避免泄露密钥。
        if (configured == null || configured.isBlank() || MERGED_VARIABLE.matcher(configured).find()) {
            throw new IllegalArgumentException("UPLOAD_DIR 无效，请检查每个环境变量是否独占一行");
        }
        root = Path.of(configured.trim()).toAbsolutePath().normalize();
        try {
            Files.createDirectories(root);
        } catch (IOException ex) {
            throw new IllegalStateException("无法创建上传目录，请检查 UPLOAD_DIR", ex);
        }
    }

    public Path root() {
        return root;
    }
}
