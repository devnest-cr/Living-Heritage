package com.heritage.museum.controller;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.heritage.museum.service.AdminUserService;
import com.heritage.museum.entity.Role;
import com.heritage.museum.dto.CreateUserRequest;
import com.heritage.museum.dto.ResetPasswordRequest;
import com.heritage.museum.dto.UpdateRoleRequest;
import com.heritage.museum.dto.UpdateStatusRequest;
import com.heritage.museum.dto.AdminUserView;
import com.heritage.museum.common.PageResult;
import com.heritage.museum.common.Result;

import jakarta.validation.Valid;

/**
 * 系统管理 - 用户管理。路径规则已在 SecurityConfig 限定 ADMIN，这里再加一层方法级校验。
 */
@RestController
@RequestMapping("/api/admin/users")
@PreAuthorize("hasRole('ADMIN')")
public class AdminUserController {

    private final AdminUserService adminUserService;

    public AdminUserController(AdminUserService adminUserService) {
        this.adminUserService = adminUserService;
    }

    /** GET /api/admin/users?keyword=&role=EDITOR&enabled=true&page=1&size=10 */
    @GetMapping
    public Result<PageResult<AdminUserView>> list(
            @RequestParam(name = "keyword", required = false) String keyword,
            @RequestParam(name = "role", required = false) Role role,
            @RequestParam(name = "enabled", required = false) Boolean enabled,
            @RequestParam(name = "page", defaultValue = "1") int page,
            @RequestParam(name = "size", defaultValue = "10") int size) {
        return Result.ok(adminUserService.list(keyword, role, enabled, page, size));
    }

    @GetMapping("/{id}")
    public Result<AdminUserView> get(@PathVariable("id") Long id) {
        return Result.ok(adminUserService.get(id));
    }

    @PostMapping
    public Result<AdminUserView> create(@Valid @RequestBody CreateUserRequest req) {
        return Result.ok(adminUserService.create(req));
    }

    @PutMapping("/{id}/role")
    public Result<AdminUserView> updateRole(@PathVariable("id") Long id, @Valid @RequestBody UpdateRoleRequest req) {
        return Result.ok(adminUserService.updateRole(id, req.role()));
    }

    @PutMapping("/{id}/status")
    public Result<AdminUserView> updateStatus(@PathVariable("id") Long id,
            @Valid @RequestBody UpdateStatusRequest req) {
        return Result.ok(adminUserService.updateStatus(id, req.enabled()));
    }

    @PutMapping("/{id}/password")
    public Result<Void> resetPassword(@PathVariable("id") Long id, @Valid @RequestBody ResetPasswordRequest req) {
        adminUserService.resetPassword(id, req.newPassword());
        return Result.ok();
    }
}
