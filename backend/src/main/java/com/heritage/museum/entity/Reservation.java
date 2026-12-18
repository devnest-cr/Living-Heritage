package com.heritage.museum.entity;

import java.time.LocalDateTime;

import org.hibernate.annotations.ColumnDefault;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import jakarta.persistence.Version;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * 参观预约。
 * activeSlotId：预约有效（已预约/已核销）时等于时段 id，取消后置为 NULL。
 * 唯一约束 (user_id, active_slot_id) 保证同一用户在同一时段只有一个有效预约，
 * 并发重复提交时由数据库兜底；MySQL 唯一索引允许多个 NULL，取消后可以重新预约。
 * version 防止重复取消（名额被归还两次）以及取消和核销同时发生。
 */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "reservation",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_reservation_code", columnNames = "code"),
                @UniqueConstraint(name = "uk_reservation_user_active", columnNames = {"user_id", "active_slot_id"})
        },
        indexes = {
                @Index(name = "idx_reservation_slot", columnList = "slot_id"),
                @Index(name = "idx_reservation_user_created", columnList = "user_id, created_at")
        })
public class Reservation extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "slot_id", nullable = false, updatable = false)
    private VisitSlot slot;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false, updatable = false)
    private User user;

    /** 参观人数（含本人） */
    @Column(nullable = false, updatable = false)
    private int visitors;

    @Column(name = "contact_name", nullable = false, length = 20)
    private String contactName;

    @Column(name = "contact_phone", nullable = false, length = 11)
    private String contactPhone;

    /** 入馆核销用的预约码 */
    @Column(nullable = false, length = 8, updatable = false)
    private String code;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private ReservationStatus status = ReservationStatus.BOOKED;

    @Column(name = "active_slot_id")
    private Long activeSlotId;

    @Column(name = "cancelled_at")
    private LocalDateTime cancelledAt;

    @Column(name = "verified_at")
    private LocalDateTime verifiedAt;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "verified_by")
    private User verifiedBy;

    @Version
    @Setter(AccessLevel.NONE)
    @ColumnDefault("0")
    @Column(nullable = false)
    private int version;
}
