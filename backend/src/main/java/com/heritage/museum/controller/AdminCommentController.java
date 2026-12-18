package com.heritage.museum.controller;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.heritage.museum.common.PageResult;
import com.heritage.museum.common.Result;
import com.heritage.museum.dto.AdminCommentView;
import com.heritage.museum.dto.ReasonRequest;
import com.heritage.museum.entity.CommentStatus;
import com.heritage.museum.entity.ContentType;
import com.heritage.museum.service.AdminCommentService;

import jakarta.validation.Valid;

/** 内容后台 - 评论管理（审核员/管理员）。 */
@RestController
@RequestMapping("/api/admin/comments")
@PreAuthorize("hasAnyRole('AUDITOR', 'ADMIN')")
public class AdminCommentController {

    private final AdminCommentService adminCommentService;

    public AdminCommentController(AdminCommentService adminCommentService) {
        this.adminCommentService = adminCommentService;
    }

    /** GET /api/admin/comments?type=ITEM&targetId=&status=VISIBLE&keyword=&page=1&size=20 */
    @GetMapping
    public Result<PageResult<AdminCommentView>> list(
            @RequestParam(name = "type", required = false) ContentType type,
            @RequestParam(name = "targetId", required = false) Long targetId,
            @RequestParam(name = "status", required = false) CommentStatus status,
            @RequestParam(name = "keyword", required = false) String keyword,
            @RequestParam(name = "page", defaultValue = "1") int page,
            @RequestParam(name = "size", defaultValue = "20") int size) {
        return Result.ok(adminCommentService.list(type, targetId, status, keyword, page, size));
    }

    /** 请求体可选：{ "reason": "..." } */
    @PostMapping("/{id}/hide")
    public Result<AdminCommentView> hide(@PathVariable("id") Long id,
            @Valid @RequestBody(required = false) ReasonRequest req) {
        return Result.ok(adminCommentService.hide(id, req == null ? null : req.reason()));
    }

    @PostMapping("/{id}/show")
    public Result<AdminCommentView> show(@PathVariable("id") Long id) {
        return Result.ok(adminCommentService.show(id));
    }

    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable("id") Long id) {
        adminCommentService.delete(id);
        return Result.ok();
    }
}
