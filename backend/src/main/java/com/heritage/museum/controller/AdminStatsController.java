package com.heritage.museum.controller;

import java.time.LocalDate;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.heritage.museum.common.Result;
import com.heritage.museum.dto.AdminOverviewView;
import com.heritage.museum.dto.AuditStatsView;
import com.heritage.museum.dto.ReservationTrendView;
import com.heritage.museum.service.StatsService;

import lombok.RequiredArgsConstructor;

/**
 * 后台数据看板，仅管理员。日期参数格式 yyyy-MM-dd，区间两端都包含，最长 366 天。
 */
@RestController
@RequestMapping("/api/admin/stats")
@PreAuthorize("hasRole('ADMIN')")
@RequiredArgsConstructor
public class AdminStatsController {

    private final StatsService statsService;

    /** 总览：三类内容各状态数量、待审核数、用户、评论、收藏、今日预约。 */
    @GetMapping("/overview")
    public Result<AdminOverviewView> overview() {
        return Result.ok(statsService.adminOverview());
    }

    /** 审核数量：各操作次数、按内容类型拆分、按天趋势。默认最近 30 天。 */
    @GetMapping("/audits")
    public Result<AuditStatsView> audits(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return Result.ok(statsService.auditStats(from, to));
    }

    /** 预约人数趋势（按参观日）。默认今天往前 22 天到往后 7 天。 */
    @GetMapping("/reservations")
    public Result<ReservationTrendView> reservations(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return Result.ok(statsService.reservationTrend(from, to));
    }
}
