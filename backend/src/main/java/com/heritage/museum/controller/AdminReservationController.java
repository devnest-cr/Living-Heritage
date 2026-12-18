package com.heritage.museum.controller;

import java.time.LocalDate;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.heritage.museum.common.PageResult;
import com.heritage.museum.common.Result;
import com.heritage.museum.dto.AdminReservationView;
import com.heritage.museum.dto.VerifyRequest;
import com.heritage.museum.entity.ReservationStatus;
import com.heritage.museum.service.AdminReservationService;

import jakarta.validation.Valid;

/** 系统后台 - 预约管理与入馆核销（仅管理员）。 */
@RestController
@RequestMapping("/api/admin/reservations")
@PreAuthorize("hasRole('ADMIN')")
public class AdminReservationController {

    private final AdminReservationService adminReservationService;

    public AdminReservationController(AdminReservationService adminReservationService) {
        this.adminReservationService = adminReservationService;
    }

    /** GET /api/admin/reservations?date=2026-12-16&slotId=&status=BOOKED&keyword=&page=1&size=20 */
    @GetMapping
    public Result<PageResult<AdminReservationView>> list(
            @RequestParam(name = "date", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
            @RequestParam(name = "slotId", required = false) Long slotId,
            @RequestParam(name = "status", required = false) ReservationStatus status,
            @RequestParam(name = "keyword", required = false) String keyword,
            @RequestParam(name = "page", defaultValue = "1") int page,
            @RequestParam(name = "size", defaultValue = "20") int size) {
        return Result.ok(adminReservationService.list(date, slotId, status, keyword, page, size));
    }

    /** 请求体：{ "code": "ABCD2345" } */
    @PostMapping("/verify")
    public Result<AdminReservationView> verify(@Valid @RequestBody VerifyRequest req) {
        return Result.ok(adminReservationService.verify(req.code()));
    }
}
