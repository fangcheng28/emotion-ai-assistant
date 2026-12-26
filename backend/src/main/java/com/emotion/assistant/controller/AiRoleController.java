package com.emotion.assistant.controller;

import com.emotion.assistant.common.Result;
import com.emotion.assistant.common.UserContext;
import com.emotion.assistant.dto.CreateRoleRequest;
import com.emotion.assistant.entity.AiRole;
import com.emotion.assistant.service.AiRoleService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * AI 角色与语气配置接口
 */
@RestController
@RequestMapping("/api/roles")
@RequiredArgsConstructor
public class AiRoleController {

    private final AiRoleService aiRoleService;

    @GetMapping
    public Result<List<AiRole>> listAvailableRoles() {
        Long userId = UserContext.getUserId();
        return Result.ok(aiRoleService.listAvailableRoles(userId));
    }

    @PostMapping
    public Result<AiRole> createCustomRole(@Valid @RequestBody CreateRoleRequest req) {
        Long userId = UserContext.getUserId();
        return Result.ok(aiRoleService.createRole(userId, req));
    }

    @PutMapping("/{id}")
    public Result<AiRole> updateCustomRole(
            @PathVariable("id") Long roleId,
            @Valid @RequestBody CreateRoleRequest req) {
        Long userId = UserContext.getUserId();
        return Result.ok(aiRoleService.updateRole(userId, roleId, req));
    }

    @DeleteMapping("/{id}")
    public Result<Void> deleteCustomRole(@PathVariable("id") Long roleId) {
        Long userId = UserContext.getUserId();
        aiRoleService.deleteRole(userId, roleId);
        return Result.ok();
    }
}
