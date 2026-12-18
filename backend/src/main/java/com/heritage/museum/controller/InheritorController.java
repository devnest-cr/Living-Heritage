package com.heritage.museum.controller;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.heritage.museum.common.PageResult;
import com.heritage.museum.common.Result;
import com.heritage.museum.dto.InheritorCardView;
import com.heritage.museum.dto.InheritorDetailView;
import com.heritage.museum.entity.HeritageLevel;
import com.heritage.museum.service.InheritorService;

/**
 * 前台传承人浏览，公开访问，只返回已发布内容。
 */
@RestController
@RequestMapping("/api/inheritors")
public class InheritorController {

    private final InheritorService inheritorService;

    public InheritorController(InheritorService inheritorService) {
        this.inheritorService = inheritorService;
    }

    /**
     * GET /api/inheritors?level=NATIONAL&region=浙江省&itemId=1&keyword=&sort=latest|popular&page=1&size=12
     * itemId：只看某个展品的传承人（展品详情页「相关传承人」）
     */
    @GetMapping
    public Result<PageResult<InheritorCardView>> list(
            @RequestParam(name = "level", required = false) HeritageLevel level,
            @RequestParam(name = "region", required = false) String region,
            @RequestParam(name = "itemId", required = false) Long itemId,
            @RequestParam(name = "keyword", required = false) String keyword,
            @RequestParam(name = "sort", defaultValue = "latest") String sort,
            @RequestParam(name = "page", defaultValue = "1") int page,
            @RequestParam(name = "size", defaultValue = "12") int size) {
        return Result.ok(inheritorService.list(level, region, itemId, keyword, sort, page, size));
    }

    /** 详情（含已发布的关联展品），浏览量 +1。 */
    @GetMapping("/{id}")
    public Result<InheritorDetailView> get(@PathVariable("id") Long id) {
        return Result.ok(inheritorService.get(id));
    }
}
