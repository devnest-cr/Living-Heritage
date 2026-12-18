package com.heritage.museum.dto;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

import com.heritage.museum.entity.Reservation;
import com.heritage.museum.entity.ReservationStatus;
import com.heritage.museum.entity.VisitSlot;

/**
 * 用户自己的预约。expired：已预约但时段已结束、未核销（未到场）；
 * cancellable：已预约且时段尚未开始。
 */
public record ReservationView(Long id, String code, ReservationStatus status, String statusLabel,
        boolean expired, boolean cancellable, int visitors, String contactName, String contactPhone,
        Long slotId, LocalDate visitDate, LocalTime startTime, LocalTime endTime,
        LocalDateTime createdAt, LocalDateTime cancelledAt, LocalDateTime verifiedAt) {

    public static ReservationView from(Reservation r, LocalDateTime now) {
        VisitSlot s = r.getSlot();
        boolean booked = r.getStatus() == ReservationStatus.BOOKED;
        return new ReservationView(r.getId(), r.getCode(), r.getStatus(), r.getStatus().getLabel(),
                booked && !s.endAt().isAfter(now), booked && s.startAt().isAfter(now),
                r.getVisitors(), r.getContactName(), r.getContactPhone(),
                s.getId(), s.getVisitDate(), s.getStartTime(), s.getEndTime(),
                r.getCreatedAt(), r.getCancelledAt(), r.getVerifiedAt());
    }
}
