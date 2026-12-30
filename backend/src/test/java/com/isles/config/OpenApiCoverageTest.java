package com.isles.config;

import com.isles.platform.permission.RequirePlatformPermission;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.ClassPathScanningCandidateComponentProvider;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.core.type.filter.AnnotationTypeFilter;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.yaml.snakeyaml.LoaderOptions;
import org.yaml.snakeyaml.Yaml;
import org.yaml.snakeyaml.constructor.SafeConstructor;

import java.io.IOException;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

import static org.assertj.core.api.Assertions.assertThat;

/** 真实 Spring 控制器与契约双向比对。路径变量名称可以不同， HTTP 方法、层级必须一致。 */
class OpenApiCoverageTest {
    private static final String BASE = "/api/v1";

    @Test
    void everyRestOperationIsDocumentedAndAdminOperationsDeclarePermissions() throws Exception {
        var scanner = new ClassPathScanningCandidateComponentProvider(false);
        scanner.addIncludeFilter(new AnnotationTypeFilter(RestController.class));
        Set<String> actual = new TreeSet<>();
        for (var bean : scanner.findCandidateComponents("com.isles")) {
            var type = Class.forName(bean.getBeanClassName());
            var root = AnnotatedElementUtils.findMergedAnnotation(type, RequestMapping.class);
            if (root == null) continue;
            for (var method : type.getDeclaredMethods()) {
                var route = AnnotatedElementUtils.findMergedAnnotation(method, RequestMapping.class);
                if (route == null) continue;
                for (var prefix : root.path()) {
                    if (!prefix.startsWith(BASE)) continue;
                    for (var suffix : route.path().length == 0 ? new String[]{""} : route.path()) {
                        String path = prefix.substring(BASE.length()) + suffix;
                        if (path.startsWith("/admin/") && !path.equals("/admin/me")) {
                            assertThat(type.isAnnotationPresent(RequirePlatformPermission.class)
                                    || method.isAnnotationPresent(RequirePlatformPermission.class))
                                    .as("缺少后台权限声明 %s", method).isTrue();
                        }
                        assertThat(route.method()).as("需要明确的 HTTP 方法 %s", method).isNotEmpty();
                        for (var verb : route.method()) actual.add(key(verb.name(), path));
                    }
                }
            }
        }
        assertThat(actual).isNotEmpty().containsExactlyInAnyOrderElementsOf(documented());
    }

    private Set<String> documented() throws IOException {
        LoaderOptions options = new LoaderOptions();
        options.setAllowDuplicateKeys(false);
        Set<String> result = new TreeSet<>();
        try (var input = getClass().getResourceAsStream("/openapi/isles-api.yaml")) {
            Map<String, Object> spec = new Yaml(new SafeConstructor(options)).load(input);
            Map<?, ?> paths = (Map<?, ?>) spec.get("paths");
            paths.forEach((path, item) -> {
                for (var verb : Set.of("get", "post", "patch", "delete", "put", "options", "head", "trace")) {
                    if (((Map<?, ?>) item).containsKey(verb)) {
                        assertThat(result.add(key(verb, path.toString()))).as("重复接口 %s %s", verb, path).isTrue();
                    }
                }
            });
        }
        return result;
    }

    private String key(String verb, String path) {
        return verb.toUpperCase(java.util.Locale.ROOT) + " " + path.replaceAll("\\{[^}]+}", "{}");
    }
}
