package com.heritage.museum.service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.heritage.museum.dto.SlotView;
import com.heritage.museum.entity.VisitSlot;
import com.heritage.museum.exception.BusinessException;
import com.heritage.museum.repository.VisitSlotRepository;

/** 前台预约时段查询：只返回开放预约的时段，最早从今天开始。 */
@Service
public class SlotService {

    private static final int DEFAULT_DAYS = 14;
    private static final int MAX_DAYS = 31;
    private static final String NOT_FOUND = "预约时段不存在";

    private final VisitSlotRepository slotRepository;

    public SlotService(VisitSlotRepository slotRepository) {
        this.slotRepository = slotRepository;
    }

    /** 默认返回今天起 14 天；查询范围最多 31 天，超出部分截掉。 */
    @Transactional(readOnly = true)
    public List<SlotView> list(LocalDate from, LocalDate to) {
        LocalDate today = LocalDate.now();
        LocalDate start = from == null || from.isBefore(today) ? today : from;
        LocalDate end = to == null ? start.plusDays(DEFAULT_DAYS - 1) : to;
        if (end.isBefore(start)) {
            throw BusinessException.badRequest("结束日期不能早于开始日期");
        }
        if (ChronoUnit.DAYS.between(start, end) >= MAX_DAYS) {
            end = start.plusDays(MAX_DAYS - 1);
        }
        LocalDateTime now = LocalDateTime.now();
        return slotRepository.findByEnabledTrueAndVisitDateBetweenOrderByVisitDateAscStartTimeAsc(start, end)
                .stream()
                .map(s -> SlotView.from(s, now))
                .toList();
    }

    @Transactional(readOnly = true)
    public SlotView get(Long id) {
        VisitSlot s = slotRepository.findById(id)
                .filter(VisitSlot::isEnabled)
                .orElseThrow(() -> BusinessException.notFound(NOT_FOUND));
        return SlotView.from(s, LocalDateTime.now());
    }
}
