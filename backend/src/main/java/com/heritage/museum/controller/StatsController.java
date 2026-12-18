package com.heritage.museum.controller;

import java.util.List;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.heritage.museum.common.Result;
import com.heritage.museum.dto.DistributionView;
import com.heritage.museum.dto.PublicOverviewView;
import com.heritage.museum.dto.RankingView;
import com.heritage.museum.entity.ContentType;
import com.heritage.museum.service.StatsService;

import lombok.RequiredArgsConstructor;

/**
 * 前台公开统计（无需登录），只统计已发布内容。
 */
@RestController
@RequestMapping("/api/stats/public")
@RequiredArgsConstructor
public class StatsController {

    private final StatsService statsService;

    /** 首页数字：展品、传承人、展览数量和总浏览量。 */
    @GetMapping("/overview")
    public Result<PublicOverviewView> overview() {
        return Result.ok(statsService.publicOverview());
    }

    /** 浏览量排行：type=ITEM|INHERITOR|EXHIBITION，不传则三类合并；limit 1~50，默认 10。 */
    @GetMapping("/ranking")
    public Result<List<RankingView>> ranking(@RequestParam(required = false) ContentType type,
            @RequestParam(defaultValue = "10") int limit) {
        return Result.ok(statsService.ranking(type, limit));
    }

    /** 已发布展品按分类、保护级别、地区的分布。 */
    @GetMapping("/distribution")
    public Result<DistributionView> distribution() {
        return Result.ok(statsService.distribution());
    }
}
