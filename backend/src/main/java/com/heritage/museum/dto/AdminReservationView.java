package com.heritage.museum.dto;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

import com.heritage.museum.entity.Reservation;
import com.heritage.museum.entity.ReservationStatus;
import com.heritage.museum.entity.User;
import com.heritage.museum.entity.VisitSlot;

/** 后台预约列表/核销结果。 */
public record AdminReservationView(Long id, String code, ReservationStatus status, String statusLabel,
        boolean expired, int visitors, String contactName, String contactPhone,
        Long userId, String userNickname,
        Long slotId, LocalDate visitDate, LocalTime startTime, LocalTime endTime,
        LocalDateTime createdAt, LocalDateTime cancelledAt, LocalDateTime verifiedAt, String verifiedByName) {

    public static AdminReservationView from(Reservation r, LocalDateTime now) {
        VisitSlot s = r.getSlot();
        User u = r.getUser();
        User v = r.getVerifiedBy();
        boolean expired = r.getStatus() == ReservationStatus.BOOKED && !s.endAt().isAfter(now);
        return new AdminReservationView(r.getId(), r.getCode(), r.getStatus(), r.getStatus().getLabel(),
                expired, r.getVisitors(), r.getContactName(), r.getContactPhone(),
                u.getId(), u.getNickname(),
                s.getId(), s.getVisitDate(), s.getStartTime(), s.getEndTime(),
                r.getCreatedAt(), r.getCancelledAt(), r.getVerifiedAt(), v == null ? null : v.getNickname());
    }
}
