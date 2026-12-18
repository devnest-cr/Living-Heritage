package com.heritage.museum.dto;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

import com.heritage.museum.entity.VisitSlot;

/** 前台预约时段。bookable：开放预约、还有名额且尚未开始。 */
public record SlotView(Long id, LocalDate visitDate, LocalTime startTime, LocalTime endTime,
        int capacity, int remaining, boolean bookable, String note) {

    public static SlotView from(VisitSlot s, LocalDateTime now) {
        int remaining = s.remaining();
        boolean bookable = s.isEnabled() && remaining > 0 && s.startAt().isAfter(now);
        return new SlotView(s.getId(), s.getVisitDate(), s.getStartTime(), s.getEndTime(),
                s.getCapacity(), remaining, bookable, s.getNote());
    }
}
