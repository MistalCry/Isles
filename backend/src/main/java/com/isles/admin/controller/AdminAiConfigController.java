package com.isles.admin.controller;

import com.isles.ai.dto.AiRequests;
import com.isles.agent.search.SearchLedger;
import com.isles.agent.search.SearchProvider;
import com.isles.agent.search.WebSearch;
import com.isles.ai.dto.AiResponses;
import com.isles.ai.service.AiModelConfigService;
import com.isles.common.pagination.PageResult;
import com.isles.common.security.CurrentUserProvider;
import com.isles.platform.permission.PlatformPermission;
import com.isles.platform.permission.RequirePlatformPermission;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * 平台后台 AI 配置接口（docs/03 FR-PADM-01）：LMStudio / OpenAI 兼容模型配置 CRUD、连通性测试、模型列表。
 *
 * <p>权限点 {@code AI_MANAGE}；API Key 只写不读（响应只返回掩码与是否已配置）。
 */
@RestController
@RequestMapping("/api/v1/admin/ai")
@RequiredArgsConstructor
public class AdminAiConfigController {

    private final AiModelConfigService modelConfigService;
    private final CurrentUserProvider currentUserProvider;

    private final SearchLedger ledger;
    private final WebSearch web;

    @GetMapping("/search/usage")
    @RequirePlatformPermission(PlatformPermission.AI_MANAGE)
    public java.util.Map<String, Object> usage() {
        return ledger.report();
    }

    public record SearchTest(@jakarta.validation.constraints.NotBlank
                             @jakarta.validation.constraints.Size(max = 180) String query, String modelConfigId) {}

    @PostMapping("/search/test")
    @RequirePlatformPermission(PlatformPermission.AI_MANAGE)
    public SearchProvider.Batch testSearch(@Valid @RequestBody SearchTest request) {
        return web.lookup(currentUserProvider.requireUserId(), "ADMIN",
                modelConfigService.findEnabled(request.modelConfigId()), request.query(), null, 5, false);
    }

    @GetMapping("/models")
    @RequirePlatformPermission(PlatformPermission.AI_MANAGE)
    public PageResult<AiResponses.ModelResponse> models() {
        return new PageResult<>(modelConfigService.listAll().stream()
                .map(modelConfigService::toResponse)
                .toList(), null);
    }

    @PostMapping("/models")
    @ResponseStatus(HttpStatus.CREATED)
    @RequirePlatformPermission(PlatformPermission.AI_MANAGE)
    public AiResponses.ModelResponse create(@Valid @RequestBody AiRequests.ModelConfigRequest request) {
        return modelConfigService.create(request, currentUserProvider.requireUserId());
    }

    @PutMapping("/models/{id}")
    @RequirePlatformPermission(PlatformPermission.AI_MANAGE)
    public AiResponses.ModelResponse update(@PathVariable String id,
                                            @Valid @RequestBody AiRequests.ModelConfigRequest request) {
        return modelConfigService.update(id, request);
    }

    @DeleteMapping("/models/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @RequirePlatformPermission(PlatformPermission.AI_MANAGE)
    public void delete(@PathVariable String id) {
        modelConfigService.delete(id);
    }

    /**
     * 用已保存配置测试连通性（拉取 /models 列表）。
     */
    @PostMapping("/models/{id}/test")
    @RequirePlatformPermission(PlatformPermission.AI_MANAGE)
    public AiResponses.ConnectionTestResponse test(@PathVariable String id) {
        return modelConfigService.testConnection(id);
    }

    /**
     * 用未保存配置测试连通性（表单「测试连接」）。
     */
    @PostMapping("/test-connection")
    @RequirePlatformPermission(PlatformPermission.AI_MANAGE)
    public AiResponses.ConnectionTestResponse testConnection(
            @Valid @RequestBody AiRequests.TestConnectionRequest request) {
        return modelConfigService.testConnection(request);
    }

    /**
     * 拉取上游模型列表，便于管理后台选择模型 ID。
     */
    @GetMapping("/models/{id}/remote-models")
    @RequirePlatformPermission(PlatformPermission.AI_MANAGE)
    public PageResult<String> remoteModels(@PathVariable String id) {
        return new PageResult<>(modelConfigService.remoteModels(id), null);
    }

    @GetMapping("/status")
    @RequirePlatformPermission(PlatformPermission.AI_MANAGE)
    public AiResponses.AiStatusResponse status() {
        return modelConfigService.status();
    }
}
