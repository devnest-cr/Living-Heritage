package com.heritage.museum.service;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.heritage.museum.common.PageResult;
import com.heritage.museum.common.QueryHelper;
import com.heritage.museum.dto.AdminSlotView;
import com.heritage.museum.dto.SlotBatchRequest;
import com.heritage.museum.dto.SlotBatchResult;
import com.heritage.museum.dto.SlotRequest;
import com.heritage.museum.dto.SlotTimeRange;
import com.heritage.museum.entity.VisitSlot;
import com.heritage.museum.exception.BusinessException;
import com.heritage.museum.repository.ReservationRepository;
import com.heritage.museum.repository.VisitSlotRepository;
import com.heritage.museum.security.SecurityUtils;

/**
 * 后台预约时段管理（仅管理员）。
 * 同一天的时段不能重叠；已有人预约的时段不能改日期和时间，容量不能小于已预约人数；
 * 有过预约记录的时段不能删除，只能停止预约。
 */
@Service
public class AdminSlotService {

    private static final Logger log = LoggerFactory.getLogger(AdminSlotService.class);
    private static final String NOT_FOUND = "预约时段不存在";
    private static final int DEFAULT_DAYS = 31;
    private static final int MAX_BATCH_DAYS = 62;

    private final VisitSlotRepository slotRepository;
    private final ReservationRepository reservationRepository;

    public AdminSlotService(VisitSlotRepository slotRepository, ReservationRepository reservationRepository) {
        this.slotRepository = slotRepository;
        this.reservationRepository = reservationRepository;
    }

    /** 默认从今天起 31 天，按日期和开始时间排序。 */
    @Transactional(readOnly = true)
    public PageResult<AdminSlotView> list(LocalDate from, LocalDate to, int page, int size) {
        LocalDate start = from == null ? LocalDate.now() : from;
        LocalDate end = to == null ? start.plusDays(DEFAULT_DAYS - 1) : to;
        if (end.isBefore(start)) {
            throw BusinessException.badRequest("结束日期不能早于开始日期");
        }
        Sort order = Sort.by(Sort.Order.asc("visitDate"), Sort.Order.asc("startTime"), Sort.Order.asc("id"));
        return PageResult.of(
                slotRepository.findByVisitDateBetween(start, end, QueryHelper.pageable(page, size, order)),
                AdminSlotView::from);
    }

    @Transactional
    public AdminSlotView create(SlotRequest req) {
        checkTimes(req.visitDate(), req.startTime(), req.endTime(), LocalDateTime.now());
        checkNoOverlap(req.visitDate(), req.startTime(), req.endTime(), 0L);
        VisitSlot s = new VisitSlot();
        s.setVisitDate(req.visitDate());
        s.setStartTime(req.startTime());
        s.setEndTime(req.endTime());
        s.setCapacity(req.capacity());
        s.setEnabled(req.enabled() == null || req.enabled());
        s.setNote(trimToNull(req.note()));
        slotRepository.saveAndFlush(s);
        log.info("{} 新建了预约时段 #{}：{} {}-{}，名额 {}", SecurityUtils.current().username(), s.getId(),
                s.getVisitDate(), s.getStartTime(), s.getEndTime(), s.getCapacity());
        return AdminSlotView.from(s);
    }

    /** 批量生成：跳过闭馆日；和已有时段重叠、或今天已经过了开始时间的跳过。 */
    @Transactional
    public SlotBatchResult batch(SlotBatchRequest req) {
        LocalDate today = LocalDate.now();
        LocalDateTime now = LocalDateTime.now();
        LocalDate from = req.fromDate();
        LocalDate to = req.toDate();
        if (from.isBefore(today)) {
            throw BusinessException.badRequest("开始日期不能早于今天");
        }
        if (to.isBefore(from)) {
            throw BusinessException.badRequest("结束日期不能早于开始日期");
        }
        if (ChronoUnit.DAYS.between(from, to) >= MAX_BATCH_DAYS) {
            throw BusinessException.badRequest("一次最多生成 " + MAX_BATCH_DAYS + " 天的时段");
        }
        List<SlotTimeRange> times = req.times().stream()
                .sorted(Comparator.comparing(SlotTimeRange::startTime))
                .toList();
        for (int i = 0; i < times.size(); i++) {
            SlotTimeRange t = times.get(i);
            if (!t.endTime().isAfter(t.startTime())) {
                throw BusinessException.badRequest("时间段 " + t.startTime() + " 的结束时间必须晚于开始时间");
            }
            if (i > 0 && t.startTime().isBefore(times.get(i - 1).endTime())) {
                throw BusinessException.badRequest("时间段之间不能重叠");
            }
        }
        Set<DayOfWeek> closed = req.closedDays() == null ? Set.of() : new HashSet<>(req.closedDays());
        Map<LocalDate, List<VisitSlot>> existing = slotRepository.findByVisitDateBetween(from, to).stream()
                .collect(Collectors.groupingBy(VisitSlot::getVisitDate));
        String note = trimToNull(req.note());

        List<VisitSlot> created = new ArrayList<>();
        int skipped = 0;
        for (LocalDate d = from; !d.isAfter(to); d = d.plusDays(1)) {
            if (closed.contains(d.getDayOfWeek())) {
                continue;
            }
            List<VisitSlot> sameDay = existing.getOrDefault(d, List.of());
            for (SlotTimeRange t : times) {
                boolean overlap = sameDay.stream().anyMatch(s ->
                        s.getStartTime().isBefore(t.endTime()) && s.getEndTime().isAfter(t.startTime()));
                if (overlap || !LocalDateTime.of(d, t.startTime()).isAfter(now)) {
                    skipped++;
                    continue;
                }
                VisitSlot s = new VisitSlot();
                s.setVisitDate(d);
                s.setStartTime(t.startTime());
                s.setEndTime(t.endTime());
                s.setCapacity(req.capacity());
                s.setEnabled(true);
                s.setNote(note);
                created.add(s);
            }
        }
        slotRepository.saveAll(created);
        log.info("{} 批量生成预约时段 {} 至 {}：新建 {} 个，跳过 {} 个", SecurityUtils.current().username(),
                from, to, created.size(), skipped);
        return new SlotBatchResult(created.size(), skipped);
    }

    /**
     * 修改时段。保存时带 version 检查：读取之后若有新的预约或取消（会让 version 自增），
     * 会抛乐观锁冲突，前端刷新后重试，避免基于过期的已预约人数做判断。
     */
    @Transactional
    public AdminSlotView update(Long id, SlotRequest req) {
        VisitSlot s = load(id);
        LocalDateTime now = LocalDateTime.now();
        if (!s.endAt().isAfter(now)) {
            throw BusinessException.conflict("已结束的时段不能修改");
        }
        boolean timeChanged = !s.getVisitDate().equals(req.visitDate())
                || !s.getStartTime().equals(req.startTime())
                || !s.getEndTime().equals(req.endTime());
        if (timeChanged) {
            if (s.getReserved() > 0) {
                throw BusinessException.conflict("该时段已有 " + s.getReserved() + " 人预约，不能修改日期和时间");
            }
            checkTimes(req.visitDate(), req.startTime(), req.endTime(), now);
            checkNoOverlap(req.visitDate(), req.startTime(), req.endTime(), s.getId());
        }
        if (req.capacity() < s.getReserved()) {
            throw BusinessException.conflict("名额不能少于已预约人数（" + s.getReserved() + " 人）");
        }
        s.setVisitDate(req.visitDate());
        s.setStartTime(req.startTime());
        s.setEndTime(req.endTime());
        s.setCapacity(req.capacity());
        s.setEnabled(req.enabled() == null || req.enabled());
        s.setNote(trimToNull(req.note()));
        slotRepository.saveAndFlush(s);
        log.info("{} 修改了预约时段 #{}", SecurityUtils.current().username(), id);
        return AdminSlotView.from(s);
    }

    /** 只能删除从未有过预约记录的时段（包括已取消的），否则请改为停止预约。 */
    @Transactional
    public void delete(Long id) {
        VisitSlot s = load(id);
        if (reservationRepository.existsBySlotId(id)) {
            throw BusinessException.conflict("该时段已有预约记录，不能删除，可以改为停止预约");
        }
        slotRepository.delete(s);
        log.info("{} 删除了预约时段 #{}：{} {}-{}", SecurityUtils.current().username(), id,
                s.getVisitDate(), s.getStartTime(), s.getEndTime());
    }

    private VisitSlot load(Long id) {
        return slotRepository.findById(id).orElseThrow(() -> BusinessException.notFound(NOT_FOUND));
    }

    private static void checkTimes(LocalDate date, LocalTime start, LocalTime end, LocalDateTime now) {
        if (!end.isAfter(start)) {
            throw BusinessException.badRequest("结束时间必须晚于开始时间");
        }
        if (!LocalDateTime.of(date, start).isAfter(now)) {
            throw BusinessException.badRequest("开始时间必须晚于当前时间");
        }
    }

    private void checkNoOverlap(LocalDate date, LocalTime start, LocalTime end, Long excludeId) {
        if (slotRepository.existsOverlap(date, start, end, excludeId)) {
            throw BusinessException.conflict("与当天已有的时段重叠");
        }
    }

    private static String trimToNull(String s) {
        if (s == null) {
            return null;
        }
        String t = s.strip();
        return t.isEmpty() ? null : t;
    }
}
