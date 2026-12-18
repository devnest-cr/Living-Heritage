package com.heritage.museum.controller;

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
import com.heritage.museum.dto.CommentRequest;
import com.heritage.museum.dto.CommentView;
import com.heritage.museum.dto.MyCommentView;
import com.heritage.museum.entity.ContentType;
import com.heritage.museum.service.CommentService;

import jakarta.validation.Valid;

/**
 * 前台评论。GET /api/comments 公开（见 SecurityConfig），其余接口需要登录。
 */
@RestController
@RequestMapping("/api/comments")
public class CommentController {

    private final CommentService commentService;

    public CommentController(CommentService commentService) {
        this.commentService = commentService;
    }

    /** GET /api/comments?type=ITEM&targetId=1&page=1&size=10 */
    @GetMapping
    public Result<PageResult<CommentView>> list(@RequestParam("type") ContentType type,
            @RequestParam("targetId") Long targetId,
            @RequestParam(name = "page", defaultValue = "1") int page,
            @RequestParam(name = "size", defaultValue = "10") int size) {
        return Result.ok(commentService.list(type, targetId, page, size));
    }

    /** 请求体：{ "type": "ITEM", "targetId": 1, "content": "..." } */
    @PostMapping
    public Result<CommentView> post(@Valid @RequestBody CommentRequest req) {
        return Result.ok(commentService.post(req));
    }

    @GetMapping("/mine")
    public Result<PageResult<MyCommentView>> mine(
            @RequestParam(name = "page", defaultValue = "1") int page,
            @RequestParam(name = "size", defaultValue = "10") int size) {
        return Result.ok(commentService.mine(page, size));
    }

    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable("id") Long id) {
        commentService.deleteOwn(id);
        return Result.ok();
    }
}
