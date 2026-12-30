package com.isles.agent.follow;

import com.isles.agent.follow.dto.AgentFollowDtos;
import com.isles.agent.service.AgentProfileService;
import com.isles.common.pagination.PageResult;
import com.isles.platform.permission.PlatformPermission;
import com.isles.platform.permission.RequirePlatformPermission;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * AI 事件跟进后台只读接口（V22）：查看追踪任务、来源与最近检查状态。
 */
@RestController
@RequestMapping("/api/v1/admin/agents")
@RequiredArgsConstructor
public class AgentFollowAdminController {

    private final AgentProfileService profileService;
    private final AgentFollowUpService followUpService;

    @GetMapping("/{id}/follow-ups")
    @RequirePlatformPermission(PlatformPermission.AGENT_MANAGE)
    public PageResult<AgentFollowDtos.TaskView> list(@PathVariable String id) {
        profileService.requireProfile(id);
        return new PageResult<>(followUpService.listForAgent(id), null);
    }
}
