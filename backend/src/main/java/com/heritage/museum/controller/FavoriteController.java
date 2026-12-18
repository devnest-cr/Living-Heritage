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
import com.heritage.museum.dto.FavoriteRequest;
import com.heritage.museum.dto.FavoriteStatusView;
import com.heritage.museum.dto.FavoriteView;
import com.heritage.museum.entity.ContentType;
import com.heritage.museum.service.FavoriteService;

import jakarta.validation.Valid;

/** 收藏，需要登录（SecurityConfig 中 anyRequest().authenticated()）。 */
@RestController
@RequestMapping("/api/favorites")
public class FavoriteController {

    private final FavoriteService favoriteService;

    public FavoriteController(FavoriteService favoriteService) {
        this.favoriteService = favoriteService;
    }

    /** 请求体：{ "type": "ITEM", "targetId": 1 } */
    @PostMapping
    public Result<FavoriteStatusView> add(@Valid @RequestBody FavoriteRequest req) {
        return Result.ok(favoriteService.add(req));
    }

    /** DELETE /api/favorites/ITEM/1 */
    @DeleteMapping("/{type}/{targetId}")
    public Result<FavoriteStatusView> remove(@PathVariable("type") ContentType type,
            @PathVariable("targetId") Long targetId) {
        return Result.ok(favoriteService.remove(type, targetId));
    }

    /** GET /api/favorites/status?type=ITEM&targetId=1 */
    @GetMapping("/status")
    public Result<FavoriteStatusView> status(@RequestParam("type") ContentType type,
            @RequestParam("targetId") Long targetId) {
        return Result.ok(favoriteService.status(type, targetId));
    }

    /** GET /api/favorites/mine?type=ITEM&page=1&size=12 */
    @GetMapping("/mine")
    public Result<PageResult<FavoriteView>> mine(
            @RequestParam(name = "type", required = false) ContentType type,
            @RequestParam(name = "page", defaultValue = "1") int page,
            @RequestParam(name = "size", defaultValue = "12") int size) {
        return Result.ok(favoriteService.mine(type, page, size));
    }
}
