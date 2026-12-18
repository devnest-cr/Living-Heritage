package com.heritage.museum.dto;

import java.time.LocalDate;
import java.util.List;

/**
 * 预约人数趋势（按参观日，区间为 [from, to]）。汇总字段口径与 DailyStat 相同。
 */
public record ReservationTrendView(LocalDate from, LocalDate to, long bookings, long visitors,
        long verifiedVisitors, long cancelledBookings, List<DailyStat> daily) {

    /**
     * 某个参观日的数据，区间内每天都有一行。
     * bookings / visitors 不含已取消的预约；verifiedVisitors 为已核销（实际到场）人数；
     * slots / capacity 为当天全部时段数和名额之和（含已停止预约的时段）。
     */
    public record DailyStat(LocalDate date, long slots, long capacity, long bookings, long visitors,
            long verifiedVisitors, long cancelledBookings) {
    }
}
