package com.heritage.museum.entity;

/** 预约状态。已预约但时段已结束、未到场核销的，在视图里标记为 expired，状态本身不变。 */
public enum ReservationStatus {

    BOOKED("已预约"),
    CANCELLED("已取消"),
    VERIFIED("已核销");

    private final String label;

    ReservationStatus(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
