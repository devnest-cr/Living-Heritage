package com.heritage.museum.controller;

import java.time.LocalDate;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.heritage.museum.common.PageResult;
import com.heritage.museum.common.Result;
import com.heritage.museum.dto.AdminSlotView;
import com.heritage.museum.dto.SlotBatchRequest;
import com.heritage.museum.dto.SlotBatchResult;
import com.heritage.museum.dto.SlotRequest;
import com.heritage.museum.service.AdminSlotService;

import jakarta.validation.Valid;

/** 系统后台 - 预约时段管理（仅管理员）。 */
@RestController
@RequestMapping("/api/admin/slots")
@PreAuthorize("hasRole('ADMIN')")
public class AdminSlotController {

    private final AdminSlotService adminSlotService;

    public AdminSlotController(AdminSlotService adminSlotService) {
        this.adminSlotService = adminSlotService;
    }

    /** GET /api/admin/slots?from=&to=&page=1&size=20（默认今天起 31 天） */
    @GetMapping
    public Result<PageResult<AdminSlotView>> list(
            @RequestParam(name = "from", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(name = "to", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(name = "page", defaultValue = "1") int page,
            @RequestParam(name = "size", defaultValue = "20") int size) {
        return Result.ok(adminSlotService.list(from, to, page, size));
    }

    @PostMapping
    public Result<AdminSlotView> create(@Valid @RequestBody SlotRequest req) {
        return Result.ok(adminSlotService.create(req));
    }

    /**
     * 批量生成，请求体示例：
     * { "fromDate": "2026-12-21", "toDate": "2027-01-17", "capacity": 100, "closedDays": ["MONDAY"],
     *   "times": [{ "startTime": "09:00", "endTime": "11:30" }, { "startTime": "13:30", "endTime": "16:30" }] }
     */
    @PostMapping("/batch")
    public Result<SlotBatchResult> batch(@Valid @RequestBody SlotBatchRequest req) {
        return Result.ok(adminSlotService.batch(req));
    }

    @PutMapping("/{id}")
    public Result<AdminSlotView> update(@PathVariable("id") Long id, @Valid @RequestBody SlotRequest req) {
        return Result.ok(adminSlotService.update(id, req));
    }

    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable("id") Long id) {
        adminSlotService.delete(id);
        return Result.ok();
    }
}
