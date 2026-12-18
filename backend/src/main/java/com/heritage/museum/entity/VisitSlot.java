package com.heritage.museum.entity;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

import org.hibernate.annotations.ColumnDefault;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * 参观预约时段。reserved 是已预约人数，只通过 VisitSlotRepository 里带条件的 UPDATE 增减
 * （同时让 version 自增），实体保存时不会写这一列。
 * 管理员修改时段时走实体保存，带 version 检查：读取之后若有新的预约或取消，保存会失败，
 * 因此不会把容量改到已预约人数以下，也不会改掉已有人预约的时间。
 */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "visit_slot", indexes = @Index(name = "idx_visit_slot_date", columnList = "visit_date, start_time"))
public class VisitSlot extends BaseEntity {

    @Column(name = "visit_date", nullable = false)
    private LocalDate visitDate;

    @Column(name = "start_time", nullable = false)
    private LocalTime startTime;

    @Column(name = "end_time", nullable = false)
    private LocalTime endTime;

    /** 总名额（人数） */
    @Column(nullable = false)
    private int capacity;

    /** 已预约人数，只能通过原子 UPDATE 修改 */
    @Setter(AccessLevel.NONE)
    @ColumnDefault("0")
    @Column(nullable = false, updatable = false)
    private int reserved = 0;

    /** 是否开放预约；停止预约不影响已有预约 */
    @Column(nullable = false)
    private boolean enabled = true;

    @Column(length = 100)
    private String note;

    @Version
    @Setter(AccessLevel.NONE)
    @ColumnDefault("0")
    @Column(nullable = false)
    private int version;

    public int remaining() {
        return Math.max(0, capacity - reserved);
    }

    public LocalDateTime startAt() {
        return LocalDateTime.of(visitDate, startTime);
    }

    public LocalDateTime endAt() {
        return LocalDateTime.of(visitDate, endTime);
    }
}
