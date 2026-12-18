package com.heritage.museum.controller;

import java.util.List;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.heritage.museum.common.PageResult;
import com.heritage.museum.common.Result;
import com.heritage.museum.dto.AdminItemDetail;
import com.heritage.museum.dto.AdminItemView;
import com.heritage.museum.dto.AuditLogView;
import com.heritage.museum.dto.ItemRequest;
import com.heritage.museum.dto.ReasonRequest;
import com.heritage.museum.entity.ContentStatus;
import com.heritage.museum.service.AdminItemService;

import jakarta.validation.Valid;

/**
 * 内容后台 - 展品管理。编辑负责录入和提交，审核员/管理员可查看全部并执行下架。
 * 方法上的 @PreAuthorize 优先于类上的。
 */
@RestController
@RequestMapping("/api/admin/items")
@PreAuthorize("hasAnyRole('EDITOR', 'AUDITOR', 'ADMIN')")
public class AdminItemController {

    private final AdminItemService adminItemService;

    public AdminItemController(AdminItemService adminItemService) {
        this.adminItemService = adminItemService;
    }

    /** GET /api/admin/items?keyword=&status=DRAFT&category=1&page=1&size=10（编辑只能看到自己的） */
    @GetMapping
    public Result<PageResult<AdminItemView>> list(
            @RequestParam(name = "keyword", required = false) String keyword,
            @RequestParam(name = "status", required = false) ContentStatus status,
            @RequestParam(name = "category", required = false) Long category,
            @RequestParam(name = "page", defaultValue = "1") int page,
            @RequestParam(name = "size", defaultValue = "10") int size) {
        return Result.ok(adminItemService.list(keyword, status, category, page, size));
    }

    @GetMapping("/{id}")
    public Result<AdminItemDetail> get(@PathVariable("id") Long id) {
        return Result.ok(adminItemService.get(id));
    }

    /** 审核记录（提交、通过、驳回原因、下架），最新的在前 */
    @GetMapping("/{id}/audit-logs")
    public Result<List<AuditLogView>> auditLogs(@PathVariable("id") Long id) {
        return Result.ok(adminItemService.auditLogs(id));
    }

    @PostMapping
    @PreAuthorize("hasRole('EDITOR')")
    public Result<AdminItemDetail> create(@Valid @RequestBody ItemRequest req) {
        return Result.ok(adminItemService.create(req));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasRole('EDITOR')")
    public Result<AdminItemDetail> update(@PathVariable("id") Long id, @Valid @RequestBody ItemRequest req) {
        return Result.ok(adminItemService.update(id, req));
    }

    @PostMapping("/{id}/submit")
    @PreAuthorize("hasRole('EDITOR')")
    public Result<AdminItemDetail> submit(@PathVariable("id") Long id) {
        return Result.ok(adminItemService.submit(id));
    }

    /** 请求体可选：{ "reason": "..." } */
    @PostMapping("/{id}/offline")
    @PreAuthorize("hasAnyRole('AUDITOR', 'ADMIN')")
    public Result<AdminItemDetail> offline(@PathVariable("id") Long id,
            @Valid @RequestBody(required = false) ReasonRequest req) {
        return Result.ok(adminItemService.offline(id, req == null ? null : req.reason()));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('EDITOR')")
    public Result<Void> delete(@PathVariable("id") Long id) {
        adminItemService.delete(id);
        return Result.ok();
    }
}
