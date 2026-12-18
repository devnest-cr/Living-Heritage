package com.heritage.museum.service;

import java.security.SecureRandom;
import java.time.LocalDateTime;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.heritage.museum.common.PageResult;
import com.heritage.museum.common.QueryHelper;
import com.heritage.museum.dto.ReservationRequest;
import com.heritage.museum.dto.ReservationView;
import com.heritage.museum.entity.Reservation;
import com.heritage.museum.entity.ReservationStatus;
import com.heritage.museum.entity.VisitSlot;
import com.heritage.museum.exception.BusinessException;
import com.heritage.museum.repository.ReservationRepository;
import com.heritage.museum.repository.UserRepository;
import com.heritage.museum.repository.VisitSlotRepository;
import com.heritage.museum.security.CurrentUser;
import com.heritage.museum.security.SecurityUtils;

/**
 * 用户的参观预约：预约、我的预约、取消。
 * 名额通过 VisitSlotRepository.tryReserve 的条件 UPDATE 扣减，不会超订；
 * 同一时段重复预约由唯一约束 (user_id, active_slot_id) 兜底，冲突时整个事务回滚，扣掉的名额一起撤销。
 */
@Service
public class ReservationService {

    private static final Logger log = LoggerFactory.getLogger(ReservationService.class);
    private static final String NOT_FOUND = "预约不存在";
    /** 每个用户最多同时持有的未使用预约数 */
    private static final int MAX_ACTIVE = 3;
    /** 预约码字符集：去掉了容易混淆的 I、L、O、0、1 */
    private static final String CODE_ALPHABET = "ABCDEFGHJKMNPQRSTUVWXYZ23456789";
    private static final int CODE_LENGTH = 8;
    private static final SecureRandom RANDOM = new SecureRandom();

    private final ReservationRepository reservationRepository;
    private final VisitSlotRepository slotRepository;
    private final UserRepository userRepository;

    public ReservationService(ReservationRepository reservationRepository, VisitSlotRepository slotRepository,
            UserRepository userRepository) {
        this.reservationRepository = reservationRepository;
        this.slotRepository = slotRepository;
        this.userRepository = userRepository;
    }

    @Transactional
    public ReservationView book(ReservationRequest req) {
        CurrentUser me = SecurityUtils.current();
        LocalDateTime now = LocalDateTime.now();
        VisitSlot slot = slotRepository.findById(req.slotId())
                .orElseThrow(() -> BusinessException.notFound("预约时段不存在"));
        if (!slot.isEnabled()) {
            throw BusinessException.conflict("该时段暂未开放预约");
        }
        if (!slot.startAt().isAfter(now)) {
            throw BusinessException.conflict("该时段已开始或已结束，请选择其他时段");
        }
        if (reservationRepository.existsByUserIdAndActiveSlotId(me.id(), slot.getId())) {
            throw BusinessException.conflict("你已经预约过这个时段");
        }
        long active = reservationRepository.countByUserAndStatusFrom(me.id(), ReservationStatus.BOOKED,
                now.toLocalDate());
        if (active >= MAX_ACTIVE) {
            throw BusinessException.conflict("最多同时持有 " + MAX_ACTIVE + " 个未使用的预约，请先使用或取消已有预约");
        }
        int visitors = req.visitors();
        if (slotRepository.tryReserve(slot.getId(), visitors) == 0) {
            throw BusinessException.conflict("该时段剩余名额不足，请减少人数或选择其他时段");
        }

        Reservation r = new Reservation();
        r.setSlot(slot);
        r.setUser(userRepository.getReferenceById(me.id()));
        r.setVisitors(visitors);
        r.setContactName(req.contactName().strip());
        r.setContactPhone(req.contactPhone().strip());
        r.setCode(newCode());
        r.setStatus(ReservationStatus.BOOKED);
        r.setActiveSlotId(slot.getId());
        try {
            reservationRepository.saveAndFlush(r);
        } catch (DataIntegrityViolationException ex) {
            // 并发重复提交：唯一约束冲突，抛出后事务回滚，tryReserve 扣掉的名额一并撤销
            throw BusinessException.conflict("你已经预约过这个时段");
        }
        log.info("{} 预约了时段 #{}（{} {}），{} 人，预约 #{}", me.username(), slot.getId(),
                slot.getVisitDate(), slot.getStartTime(), visitors, r.getId());
        return ReservationView.from(r, now);
    }

    /** 我的预约，最新的在前；status 为空时返回全部。 */
    @Transactional(readOnly = true)
    public PageResult<ReservationView> mine(ReservationStatus status, int page, int size) {
        CurrentUser me = SecurityUtils.current();
        LocalDateTime now = LocalDateTime.now();
        Pageable pageable = QueryHelper.pageable(page, size,
                Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("id")));
        Page<Reservation> result = status == null
                ? reservationRepository.findByUserId(me.id(), pageable)
                : reservationRepository.findByUserIdAndStatus(me.id(), status, pageable);
        return PageResult.of(result, r -> ReservationView.from(r, now));
    }

    @Transactional(readOnly = true)
    public ReservationView get(Long id) {
        return ReservationView.from(loadOwn(id), LocalDateTime.now());
    }

    /** 取消预约：只能取消未使用、且时段尚未开始的预约，名额归还。 */
    @Transactional
    public ReservationView cancel(Long id) {
        Reservation r = loadOwn(id);
        LocalDateTime now = LocalDateTime.now();
        if (r.getStatus() != ReservationStatus.BOOKED) {
            throw BusinessException.conflict("当前状态为「" + r.getStatus().getLabel() + "」，不能取消");
        }
        if (!r.getSlot().startAt().isAfter(now)) {
            throw BusinessException.conflict("参观时段已开始，不能取消");
        }
        r.setStatus(ReservationStatus.CANCELLED);
        r.setActiveSlotId(null);
        r.setCancelledAt(now);
        // 先保存预约（带 version 检查），重复取消或同时核销时在这里冲突，不会重复归还名额
        reservationRepository.saveAndFlush(r);
        slotRepository.release(r.getSlot().getId(), r.getVisitors());
        log.info("{} 取消了预约 #{}", SecurityUtils.current().username(), id);
        return ReservationView.from(r, now);
    }

    /** 只能访问自己的预约，别人的按不存在处理。 */
    private Reservation loadOwn(Long id) {
        Reservation r = reservationRepository.findWithSlotById(id)
                .orElseThrow(() -> BusinessException.notFound(NOT_FOUND));
        if (!r.getUser().getId().equals(SecurityUtils.current().id())) {
            throw BusinessException.notFound(NOT_FOUND);
        }
        return r;
    }

    private String newCode() {
        for (int attempt = 0; attempt < 5; attempt++) {
            StringBuilder sb = new StringBuilder(CODE_LENGTH);
            for (int i = 0; i < CODE_LENGTH; i++) {
                sb.append(CODE_ALPHABET.charAt(RANDOM.nextInt(CODE_ALPHABET.length())));
            }
            String code = sb.toString();
            if (!reservationRepository.existsByCode(code)) {
                return code;
            }
        }
        throw new IllegalStateException("生成预约码失败");
    }
}
