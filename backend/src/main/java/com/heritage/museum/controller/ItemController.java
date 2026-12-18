package com.heritage.museum.controller;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.heritage.museum.common.PageResult;
import com.heritage.museum.common.Result;
import com.heritage.museum.dto.ItemCardView;
import com.heritage.museum.dto.ItemDetailView;
import com.heritage.museum.entity.HeritageLevel;
import com.heritage.museum.service.ItemService;

/**
 * 前台展品浏览，公开访问，只返回已发布内容。
 */
@RestController
@RequestMapping("/api/items")
public class ItemController {

    private final ItemService itemService;

    public ItemController(ItemService itemService) {
        this.itemService = itemService;
    }

    /** GET /api/items?category=1&level=NATIONAL&region=浙江省&keyword=&sort=latest|popular&page=1&size=12 */
    @GetMapping
    public Result<PageResult<ItemCardView>> list(
            @RequestParam(name = "category", required = false) Long category,
            @RequestParam(name = "level", required = false) HeritageLevel level,
            @RequestParam(name = "region", required = false) String region,
            @RequestParam(name = "keyword", required = false) String keyword,
            @RequestParam(name = "sort", defaultValue = "latest") String sort,
            @RequestParam(name = "page", defaultValue = "1") int page,
            @RequestParam(name = "size", defaultValue = "12") int size) {
        return Result.ok(itemService.list(category, level, region, keyword, sort, page, size));
    }

    /** 详情，浏览量 +1。 */
    @GetMapping("/{id}")
    public Result<ItemDetailView> get(@PathVariable("id") Long id) {
        return Result.ok(itemService.get(id));
    }
}
