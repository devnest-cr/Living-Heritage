package com.heritage.museum.service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.heritage.museum.common.PageResult;
import com.heritage.museum.common.QueryHelper;
import com.heritage.museum.dto.AdminReservationView;
import com.heritage.museum.entity.Reservation;
import com.heritage.museum.entity.ReservationStatus;
import com.heritage.museum.exception.BusinessException;
import com.heritage.museum.repository.ReservationRepository;
import com.heritage.museum.repository.UserRepository;
import com.heritage.museum.security.CurrentUser;
import com.heritage.museum.security.SecurityUtils;

import jakarta.persistence.criteria.Predicate;

/** 后台预约管理（仅管理员）：查询预约、入馆核销。 */
@Service
public class AdminReservationService {

    private static final Logger log = LoggerFactory.getLogger(AdminReservationService.class);

    private final ReservationRepository reservationRepository;
    private final UserRepository userRepository;

    public AdminReservationService(ReservationRepository reservationRepository, UserRepository userRepository) {
        this.reservationRepository = reservationRepository;
        this.userRepository = userRepository;
    }

    /** keyword 匹配预约码（不区分大小写）、手机号（精确）或联系人姓名（模糊）。 */
    @Transactional(readOnly = true)
    public PageResult<AdminReservationView> list(LocalDate date, Long slotId, ReservationStatus status,
            String keyword, int page, int size) {
        LocalDateTime now = LocalDateTime.now();
        Sort order = Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("id"));
        return PageResult.of(
                reservationRepository.findAll(filter(date, slotId, status, keyword),
                        QueryHelper.pageable(page, size, order)),
                r -> AdminReservationView.from(r, now));
    }

    /** 入馆核销：只能核销参观当天、状态为已预约的预约。 */
    @Transactional
    public AdminReservationView verify(String rawCode) {
        CurrentUser me = SecurityUtils.current();
        String code = rawCode.replaceAll("[\\s-]", "").toUpperCase(Locale.ROOT);
        Reservation r = reservationRepository.findByCode(code)
                .orElseThrow(() -> BusinessException.notFound("预约码不存在"));
        LocalDateTime now = LocalDateTime.now();
        switch (r.getStatus()) {
            case CANCELLED -> throw BusinessException.conflict("该预约已取消");
            case VERIFIED -> throw BusinessException.conflict("该预约已于 " + r.getVerifiedAt() + " 核销");
            case BOOKED -> {
            }
        }
        LocalDate visitDate = r.getSlot().getVisitDate();
        if (!visitDate.equals(now.toLocalDate())) {
            throw BusinessException.conflict("该预约的参观日期是 " + visitDate + "，只能在当天核销");
        }
        r.setStatus(ReservationStatus.VERIFIED);
        r.setVerifiedAt(now);
        r.setVerifiedBy(userRepository.getReferenceById(me.id()));
        // 带 version 检查：和用户取消同时发生时只有一个能成功
        reservationRepository.saveAndFlush(r);
        log.info("{} 核销了预约 #{}（{} 人）", me.username(), r.getId(), r.getVisitors());
        return AdminReservationView.from(r, now);
    }

    private static Specification<Reservation> filter(LocalDate date, Long slotId, ReservationStatus status,
            String keyword) {
        String kw = keyword == null ? "" : keyword.strip();
        String pattern = QueryHelper.containsPattern(kw);
        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (date != null) {
                predicates.add(cb.equal(root.get("slot").get("visitDate"), date));
            }
            if (slotId != null) {
                predicates.add(cb.equal(root.get("slot").get("id"), slotId));
            }
            if (status != null) {
                predicates.add(cb.equal(root.get("status"), status));
            }
            if (pattern != null) {
                predicates.add(cb.or(
                        cb.equal(root.get("code"), kw.toUpperCase(Locale.ROOT)),
                        cb.equal(root.get("contactPhone"), kw),
                        cb.like(cb.lower(root.<String>get("contactName")), pattern, QueryHelper.LIKE_ESCAPE)));
            }
            return cb.and(predicates.toArray(new Predicate[0]));
        };
    }
}
