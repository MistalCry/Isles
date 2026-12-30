package com.isles.ai.dto;

import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 模型配置请求的 Bean Validation 约束：思考模式白名单必须与 Provider 支持的模式一致，
 * 否则后台保存时会被 400 拦下（百炼 ENABLE_THINKING 曾因此无法保存）。
 */
class AiRequestsValidationTest {

    private final Validator validator = Validation.buildDefaultValidatorFactory().getValidator();

    @Test
    void should_accept_enable_thinking_mode() {
        assertThat(validator.validate(request("ENABLE_THINKING"))).isEmpty();
    }

    @Test
    void should_reject_unknown_thinking_mode() {
        assertThat(validator.validate(request("UNKNOWN_MODE")))
                .extracting(violation -> violation.getPropertyPath().toString())
                .containsExactly("thinkingMode");
    }

    private AiRequests.ModelConfigRequest request(String thinkingMode) {
        return new AiRequests.ModelConfigRequest(
                "阿里云百炼 Qwen3.8 Flash",
                "https://llm-qt5xeela0um8e9v1.cn-beijing.maas.aliyuncs.com/compatible-mode/v1",
                "sk-test",
                "qwen3.8-flash",
                false,
                true,
                thinkingMode,
                true,
                true,
                120,
                4096,
                true,
                null, null, null, null);
    }
}
