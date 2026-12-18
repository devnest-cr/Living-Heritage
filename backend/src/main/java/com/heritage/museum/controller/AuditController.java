package com.heritage.museum.controller;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.heritage.museum.common.PageResult;
import com.heritage.museum.common.Result;
import com.heritage.museum.dto.AuditDecisionRequest;
import com.heritage.museum.dto.AuditDetailView;
import com.heritage.museum.dto.AuditLogView;
import com.heritage.museum.dto.AuditTaskView;
import com.heritage.museum.entity.AuditAction;
import com.heritage.museum.entity.ContentType;
import com.heritage.museum.service.AuditLogService;
import com.heritage.museum.service.AuditService;

import jakarta.validation.Valid;

/**
 * 审核台。路径级已限定 AUDITOR / ADMIN（SecurityConfig），这里再加一层方法级校验。
 * type 取值：ITEM / INHERITOR / EXHIBITION。
 */
@RestController
@RequestMapping("/api/admin/audits")
@PreAuthorize("hasAnyRole('AUDITOR', 'ADMIN')")
public class AuditController {

    private final AuditService auditService;
    private final AuditLogService auditLogService;

    public AuditController(AuditService auditService, AuditLogService auditLogService) {
        this.auditService = auditService;
        this.auditLogService = auditLogService;
    }

    /** GET /api/admin/audits/pending?type=ITEM&keyword=&page=1&size=10，先提交的排在前面 */
    @GetMapping("/pending")
    public Result<PageResult<AuditTaskView>> pending(
            @RequestParam(name = "type", defaultValue = "ITEM") ContentType type,
            @RequestParam(name = "keyword", required = false) String keyword,
            @RequestParam(name = "page", defaultValue = "1") int page,
            @RequestParam(name = "size", defaultValue = "10") int size) {
        return Result.ok(auditService.pending(type, keyword, page, size));
    }

    /** GET /api/admin/audits/logs?type=ITEM&contentId=1&action=REJECT&page=1&size=20 */
    @GetMapping("/logs")
    public Result<PageResult<AuditLogView>> logs(
            @RequestParam(name = "type", required = false) ContentType type,
            @RequestParam(name = "contentId", required = false) Long contentId,
            @RequestParam(name = "action", required = false) AuditAction action,
            @RequestParam(name = "page", defaultValue = "1") int page,
            @RequestParam(name = "size", defaultValue = "20") int size) {
        return Result.ok(auditLogService.list(type, contentId, action, page, size));
    }

    /** 详情：当前内容与上一版快照的逐字段对比 + 审核记录 */
    @GetMapping("/{type}/{id}")
    public Result<AuditDetailView> detail(@PathVariable("type") ContentType type, @PathVariable("id") Long id) {
        return Result.ok(auditService.detail(type, id));
    }

    /** 请求体：{ "version": 3, "reason": "可选" } */
    @PostMapping("/{type}/{id}/approve")
    public Result<AuditDetailView> approve(@PathVariable("type") ContentType type, @PathVariable("id") Long id,
            @Valid @RequestBody AuditDecisionRequest req) {
        return Result.ok(auditService.approve(type, id, req));
    }

    /** 请求体：{ "version": 3, "reason": "必填" } */
    @PostMapping("/{type}/{id}/reject")
    public Result<AuditDetailView> reject(@PathVariable("type") ContentType type, @PathVariable("id") Long id,
            @Valid @RequestBody AuditDecisionRequest req) {
        return Result.ok(auditService.reject(type, id, req));
    }
}
