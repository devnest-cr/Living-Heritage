package com.heritage.museum.controller;

import java.time.LocalDate;
import java.util.List;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.heritage.museum.common.Result;
import com.heritage.museum.dto.SlotView;
import com.heritage.museum.service.SlotService;

/** 前台预约时段，公开访问。 */
@RestController
@RequestMapping("/api/slots")
public class SlotController {

    private final SlotService slotService;

    public SlotController(SlotService slotService) {
        this.slotService = slotService;
    }

    /** GET /api/slots?from=2026-12-16&to=2026-12-29（默认今天起 14 天，最多 31 天） */
    @GetMapping
    public Result<List<SlotView>> list(
            @RequestParam(name = "from", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(name = "to", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return Result.ok(slotService.list(from, to));
    }

    @GetMapping("/{id}")
    public Result<SlotView> get(@PathVariable("id") Long id) {
        return Result.ok(slotService.get(id));
    }
}
