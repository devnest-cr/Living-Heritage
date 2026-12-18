package com.heritage.museum.dto;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

import com.heritage.museum.entity.VisitSlot;

/** 后台预约时段列表。 */
public record AdminSlotView(Long id, LocalDate visitDate, LocalTime startTime, LocalTime endTime,
        int capacity, int reserved, int remaining, boolean enabled, String note,
        LocalDateTime createdAt, LocalDateTime updatedAt) {

    public static AdminSlotView from(VisitSlot s) {
        return new AdminSlotView(s.getId(), s.getVisitDate(), s.getStartTime(), s.getEndTime(),
                s.getCapacity(), s.getReserved(), s.remaining(), s.isEnabled(), s.getNote(),
                s.getCreatedAt(), s.getUpdatedAt());
    }
}
