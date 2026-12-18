package com.heritage.museum.repository;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.heritage.museum.entity.VisitSlot;

public interface VisitSlotRepository extends JpaRepository<VisitSlot, Long> {

    List<VisitSlot> findByEnabledTrueAndVisitDateBetweenOrderByVisitDateAscStartTimeAsc(LocalDate from, LocalDate to);

    List<VisitSlot> findByVisitDateBetween(LocalDate from, LocalDate to);

    Page<VisitSlot> findByVisitDateBetween(LocalDate from, LocalDate to, Pageable pageable);

    /** 同一天里是否有和 [start, end) 重叠的时段；excludeId 用于修改时排除自己，新建时传 0。 */
    @Query("select count(s) > 0 from VisitSlot s where s.visitDate = :date "
            + "and s.startTime < :end and s.endTime > :start and s.id <> :excludeId")
    boolean existsOverlap(@Param("date") LocalDate date, @Param("start") LocalTime start,
            @Param("end") LocalTime end, @Param("excludeId") Long excludeId);

    /**
     * 占用名额：只有开放预约且剩余名额足够时才成功，返回 0 表示名额不足或已停止预约。
     * 条件判断和扣减在同一条 UPDATE 里完成，InnoDB 行锁保证并发下不会超订。
     */
    @Modifying(flushAutomatically = true)
    @Query("update VisitSlot s set s.reserved = s.reserved + :n, s.version = s.version + 1 "
            + "where s.id = :id and s.enabled = true and s.reserved + :n <= s.capacity")
    int tryReserve(@Param("id") Long id, @Param("n") int n);

    /** 归还名额（取消预约时）。 */
    @Modifying(flushAutomatically = true)
    @Query("update VisitSlot s set s.reserved = s.reserved - :n, s.version = s.version + 1 "
            + "where s.id = :id and s.reserved >= :n")
    int release(@Param("id") Long id, @Param("n") int n);
}
