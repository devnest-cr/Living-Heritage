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
import com.heritage.museum.dto.AdminInheritorDetail;
import com.heritage.museum.dto.AdminInheritorView;
import com.heritage.museum.dto.AuditLogView;
import com.heritage.museum.dto.InheritorRequest;
import com.heritage.museum.dto.ReasonRequest;
import com.heritage.museum.entity.ContentStatus;
import com.heritage.museum.entity.HeritageLevel;
import com.heritage.museum.service.AdminInheritorService;

import jakarta.validation.Valid;

/**
 * 内容后台 - 传承人管理。编辑负责录入和提交，审核员/管理员可查看全部并执行下架。
 * 方法上的 @PreAuthorize 优先于类上的。
 */
@RestController
@RequestMapping("/api/admin/inheritors")
@PreAuthorize("hasAnyRole('EDITOR', 'AUDITOR', 'ADMIN')")
public class AdminInheritorController {

    private final AdminInheritorService adminInheritorService;

    public AdminInheritorController(AdminInheritorService adminInheritorService) {
        this.adminInheritorService = adminInheritorService;
    }

    /** GET /api/admin/inheritors?keyword=&status=DRAFT&level=NATIONAL&page=1&size=10（编辑只能看到自己的） */
    @GetMapping
    public Result<PageResult<AdminInheritorView>> list(
            @RequestParam(name = "keyword", required = false) String keyword,
            @RequestParam(name = "status", required = false) ContentStatus status,
            @RequestParam(name = "level", required = false) HeritageLevel level,
            @RequestParam(name = "page", defaultValue = "1") int page,
            @RequestParam(name = "size", defaultValue = "10") int size) {
        return Result.ok(adminInheritorService.list(keyword, status, level, page, size));
    }

    @GetMapping("/{id}")
    public Result<AdminInheritorDetail> get(@PathVariable("id") Long id) {
        return Result.ok(adminInheritorService.get(id));
    }

    /** 审核记录（提交、通过、驳回原因、下架），最新的在前 */
    @GetMapping("/{id}/audit-logs")
    public Result<List<AuditLogView>> auditLogs(@PathVariable("id") Long id) {
        return Result.ok(adminInheritorService.auditLogs(id));
    }

    @PostMapping
    @PreAuthorize("hasRole('EDITOR')")
    public Result<AdminInheritorDetail> create(@Valid @RequestBody InheritorRequest req) {
        return Result.ok(adminInheritorService.create(req));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasRole('EDITOR')")
    public Result<AdminInheritorDetail> update(@PathVariable("id") Long id,
            @Valid @RequestBody InheritorRequest req) {
        return Result.ok(adminInheritorService.update(id, req));
    }

    @PostMapping("/{id}/submit")
    @PreAuthorize("hasRole('EDITOR')")
    public Result<AdminInheritorDetail> submit(@PathVariable("id") Long id) {
        return Result.ok(adminInheritorService.submit(id));
    }

    /** 请求体可选：{ "reason": "..." } */
    @PostMapping("/{id}/offline")
    @PreAuthorize("hasAnyRole('AUDITOR', 'ADMIN')")
    public Result<AdminInheritorDetail> offline(@PathVariable("id") Long id,
            @Valid @RequestBody(required = false) ReasonRequest req) {
        return Result.ok(adminInheritorService.offline(id, req == null ? null : req.reason()));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('EDITOR')")
    public Result<Void> delete(@PathVariable("id") Long id) {
        adminInheritorService.delete(id);
        return Result.ok();
    }
}
