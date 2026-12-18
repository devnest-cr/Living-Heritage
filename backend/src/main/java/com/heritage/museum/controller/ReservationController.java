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
import com.heritage.museum.dto.ReservationRequest;
import com.heritage.museum.dto.ReservationView;
import com.heritage.museum.entity.ReservationStatus;
import com.heritage.museum.service.ReservationService;

import jakarta.validation.Valid;

/** 用户参观预约，需要登录。 */
@RestController
@RequestMapping("/api/reservations")
@PreAuthorize("isAuthenticated()")
public class ReservationController {

    private final ReservationService reservationService;

    public ReservationController(ReservationService reservationService) {
        this.reservationService = reservationService;
    }

    /** 请求体：{ "slotId": 1, "visitors": 2, "contactName": "张三", "contactPhone": "13800000000" } */
    @PostMapping
    public Result<ReservationView> book(@Valid @RequestBody ReservationRequest req) {
        return Result.ok(reservationService.book(req));
    }

    /** GET /api/reservations/mine?status=BOOKED&page=1&size=10 */
    @GetMapping("/mine")
    public Result<PageResult<ReservationView>> mine(
            @RequestParam(name = "status", required = false) ReservationStatus status,
            @RequestParam(name = "page", defaultValue = "1") int page,
            @RequestParam(name = "size", defaultValue = "10") int size) {
        return Result.ok(reservationService.mine(status, page, size));
    }

    @GetMapping("/{id}")
    public Result<ReservationView> get(@PathVariable("id") Long id) {
        return Result.ok(reservationService.get(id));
    }

    @PostMapping("/{id}/cancel")
    public Result<ReservationView> cancel(@PathVariable("id") Long id) {
        return Result.ok(reservationService.cancel(id));
    }
}
