package com.heritage.museum.controller;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.heritage.museum.common.PageResult;
import com.heritage.museum.common.Result;
import com.heritage.museum.dto.ExhibitionCardView;
import com.heritage.museum.dto.ExhibitionDetailView;
import com.heritage.museum.service.ExhibitionService;

/**
 * 前台专题展览浏览，公开访问，只返回已发布内容。
 */
@RestController
@RequestMapping("/api/exhibitions")
public class ExhibitionController {

    private final ExhibitionService exhibitionService;

    public ExhibitionController(ExhibitionService exhibitionService) {
        this.exhibitionService = exhibitionService;
    }

    /** GET /api/exhibitions?keyword=&sort=latest|popular&page=1&size=12 */
    @GetMapping
    public Result<PageResult<ExhibitionCardView>> list(
            @RequestParam(name = "keyword", required = false) String keyword,
            @RequestParam(name = "sort", defaultValue = "latest") String sort,
            @RequestParam(name = "page", defaultValue = "1") int page,
            @RequestParam(name = "size", defaultValue = "12") int size) {
        return Result.ok(exhibitionService.list(keyword, sort, page, size));
    }

    /** 详情（正文 + 按顺序排列的已发布展品），浏览量 +1。 */
    @GetMapping("/{id}")
    public Result<ExhibitionDetailView> get(@PathVariable("id") Long id) {
        return Result.ok(exhibitionService.get(id));
    }
}
