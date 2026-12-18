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
import com.heritage.museum.dto.AdminExhibitionDetail;
import com.heritage.museum.dto.AdminExhibitionView;
import com.heritage.museum.dto.AuditLogView;
import com.heritage.museum.dto.ExhibitionRequest;
import com.heritage.museum.dto.ReasonRequest;
import com.heritage.museum.entity.ContentStatus;
import com.heritage.museum.service.AdminExhibitionService;

import jakarta.validation.Valid;

/**
 * 内容后台 - 专题展览管理。编辑负责策展和提交，审核员/管理员可查看全部并执行下架。
 * 方法上的 @PreAuthorize 优先于类上的。
 */
@RestController
@RequestMapping("/api/admin/exhibitions")
@PreAuthorize("hasAnyRole('EDITOR', 'AUDITOR', 'ADMIN')")
public class AdminExhibitionController {

    private final AdminExhibitionService adminExhibitionService;

    public AdminExhibitionController(AdminExhibitionService adminExhibitionService) {
        this.adminExhibitionService = adminExhibitionService;
    }

    /** GET /api/admin/exhibitions?keyword=&status=DRAFT&page=1&size=10（编辑只能看到自己的） */
    @GetMapping
    public Result<PageResult<AdminExhibitionView>> list(
            @RequestParam(name = "keyword", required = false) String keyword,
            @RequestParam(name = "status", required = false) ContentStatus status,
            @RequestParam(name = "page", defaultValue = "1") int page,
            @RequestParam(name = "size", defaultValue = "10") int size) {
        return Result.ok(adminExhibitionService.list(keyword, status, page, size));
    }

    @GetMapping("/{id}")
    public Result<AdminExhibitionDetail> get(@PathVariable("id") Long id) {
        return Result.ok(adminExhibitionService.get(id));
    }

    /** 审核记录（提交、通过、驳回原因、下架），最新的在前 */
    @GetMapping("/{id}/audit-logs")
    public Result<List<AuditLogView>> auditLogs(@PathVariable("id") Long id) {
        return Result.ok(adminExhibitionService.auditLogs(id));
    }

    /** 请求体中 items 为完整的展品编排：[{ "itemId": 1, "note": "解说" }, ...]，按顺序展出 */
    @PostMapping
    @PreAuthorize("hasRole('EDITOR')")
    public Result<AdminExhibitionDetail> create(@Valid @RequestBody ExhibitionRequest req) {
        return Result.ok(adminExhibitionService.create(req));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasRole('EDITOR')")
    public Result<AdminExhibitionDetail> update(@PathVariable("id") Long id,
            @Valid @RequestBody ExhibitionRequest req) {
        return Result.ok(adminExhibitionService.update(id, req));
    }

    @PostMapping("/{id}/submit")
    @PreAuthorize("hasRole('EDITOR')")
    public Result<AdminExhibitionDetail> submit(@PathVariable("id") Long id) {
        return Result.ok(adminExhibitionService.submit(id));
    }

    /** 请求体可选：{ "reason": "..." } */
    @PostMapping("/{id}/offline")
    @PreAuthorize("hasAnyRole('AUDITOR', 'ADMIN')")
    public Result<AdminExhibitionDetail> offline(@PathVariable("id") Long id,
            @Valid @RequestBody(required = false) ReasonRequest req) {
        return Result.ok(adminExhibitionService.offline(id, req == null ? null : req.reason()));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('EDITOR')")
    public Result<Void> delete(@PathVariable("id") Long id) {
        adminExhibitionService.delete(id);
        return Result.ok();
    }
}
