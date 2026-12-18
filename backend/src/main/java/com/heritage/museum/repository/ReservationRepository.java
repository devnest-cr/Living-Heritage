package com.heritage.museum.repository;

import java.time.LocalDate;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.heritage.museum.entity.Reservation;
import com.heritage.museum.entity.ReservationStatus;

public interface ReservationRepository extends JpaRepository<Reservation, Long>, JpaSpecificationExecutor<Reservation> {

    /** 后台列表：一次性取出时段、预约人和核销人，避免 N+1。 */
    @Override
    @EntityGraph(attributePaths = {"slot", "user", "verifiedBy"})
    Page<Reservation> findAll(Specification<Reservation> spec, Pageable pageable);

    @EntityGraph(attributePaths = "slot")
    Page<Reservation> findByUserId(Long userId, Pageable pageable);

    @EntityGraph(attributePaths = "slot")
    Page<Reservation> findByUserIdAndStatus(Long userId, ReservationStatus status, Pageable pageable);

    @EntityGraph(attributePaths = "slot")
    Optional<Reservation> findWithSlotById(Long id);

    @EntityGraph(attributePaths = {"slot", "user"})
    Optional<Reservation> findByCode(String code);

    boolean existsByCode(String code);

    boolean existsBySlotId(Long slotId);

    boolean existsByUserIdAndActiveSlotId(Long userId, Long activeSlotId);

    /** 用户在某天及以后、指定状态的预约数（用于限制同时持有的未使用预约）。 */
    @Query("select count(r) from Reservation r where r.user.id = :userId and r.status = :status "
            + "and r.slot.visitDate >= :from")
    long countByUserAndStatusFrom(@Param("userId") Long userId, @Param("status") ReservationStatus status,
            @Param("from") LocalDate from);
}
