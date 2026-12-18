package com.heritage.museum.service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.heritage.museum.dto.AdminOverviewView;
import com.heritage.museum.dto.AuditStatsView;
import com.heritage.museum.dto.ContentStatsView;
import com.heritage.museum.dto.DistributionView;
import com.heritage.museum.dto.NamedCount;
import com.heritage.museum.dto.PublicOverviewView;
import com.heritage.museum.dto.RankingView;
import com.heritage.museum.dto.ReservationTrendView;
import com.heritage.museum.entity.AuditAction;
import com.heritage.museum.entity.CommentStatus;
import com.heritage.museum.entity.ContentStatus;
import com.heritage.museum.entity.ContentType;
import com.heritage.museum.entity.HeritageLevel;
import com.heritage.museum.entity.ReservationStatus;
import com.heritage.museum.entity.Role;
import com.heritage.museum.exception.BusinessException;
import com.heritage.museum.repository.StatsQueryRepository;
import com.heritage.museum.repository.StatsQueryRepository.AuditDayRow;
import com.heritage.museum.repository.StatsQueryRepository.AuditTypeRow;
import com.heritage.museum.repository.StatsQueryRepository.ReservationDayRow;
import com.heritage.museum.repository.StatsQueryRepository.SlotDayRow;

import lombok.RequiredArgsConstructor;

/**
 * 统计：前台公开数字（只算已发布内容）和后台看板（内容状态、审核数量、预约人数趋势）。
 * 全部是只读聚合查询；按天的序列会补齐没有数据的日期，前端画图不用再处理空缺。
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class StatsService {

    private static final int DEFAULT_DAYS = 30;
    private static final int MAX_DAYS = 366;
    private static final int MAX_RANKING = 50;
    private static final int MAX_REGIONS = 20;
    private static final ContentStatus PUBLISHED = ContentStatus.PUBLISHED;

    private final StatsQueryRepository stats;

    // ---------- 前台公开 ----------

    public PublicOverviewView publicOverview() {
        long[] items = stats.countAndViews(ContentType.ITEM, PUBLISHED);
        long[] inheritors = stats.countAndViews(ContentType.INHERITOR, PUBLISHED);
        long[] exhibitions = stats.countAndViews(ContentType.EXHIBITION, PUBLISHED);
        return new PublicOverviewView(items[0], inheritors[0], exhibitions[0],
                items[1] + inheritors[1] + exhibitions[1]);
    }

    /** 已发布内容的浏览量排行；type 为空时三类内容合并排行。limit 超出 1~50 时自动收紧。 */
    public List<RankingView> ranking(ContentType type, int limit) {
        int n = Math.clamp(limit, 1, MAX_RANKING);
        List<ContentType> types = type == null ? List.of(ContentType.values()) : List.of(type);
        return types.stream()
                .flatMap(t -> stats.topViewed(t, PUBLISHED, n).stream()
                        .map(r -> new RankingView(t, t.getLabel(), r.id(), r.name(), r.viewCount())))
                .sorted(Comparator.comparingLong(RankingView::viewCount).reversed())
                .limit(n)
                .toList();
    }

    public DistributionView distribution() {
        Map<HeritageLevel, Long> levels = stats.itemsByLevel(PUBLISHED);
        List<NamedCount> byLevel = Arrays.stream(HeritageLevel.values())
                .map(l -> new NamedCount(l.name(), l.getLabel(), levels.getOrDefault(l, 0L)))
                .toList();
        return new DistributionView(stats.itemsByCategory(PUBLISHED), byLevel,
                stats.itemsByRegion(PUBLISHED, MAX_REGIONS));
    }

    // ---------- 后台看板 ----------

    public AdminOverviewView adminOverview() {
        LocalDate today = LocalDate.now();

        Map<ContentType, Map<ContentStatus, Long>> counts = new EnumMap<>(ContentType.class);
        for (ContentType t : ContentType.values()) {
            counts.put(t, stats.countByStatus(t));
        }
        List<ContentStatsView> contents = counts.entrySet().stream()
                .map(e -> toContentStats(e.getKey(), e.getValue()))
                .toList();
        long pending = counts.values().stream()
                .mapToLong(m -> m.getOrDefault(ContentStatus.PENDING, 0L))
                .sum();

        Map<Role, Long> roles = stats.usersByRole();
        List<NamedCount> usersByRole = Arrays.stream(Role.values())
                .map(r -> new NamedCount(r.name(), r.getLabel(), roles.getOrDefault(r, 0L)))
                .toList();
        long totalUsers = roles.values().stream().mapToLong(Long::longValue).sum();
        long newUsers = stats.usersCreatedSince(today.minusDays(6).atStartOfDay());

        Map<CommentStatus, Long> comments = stats.commentsByStatus();
        List<NamedCount> commentsByStatus = Arrays.stream(CommentStatus.values())
                .map(s -> new NamedCount(s.name(), s.getLabel(), comments.getOrDefault(s, 0L)))
                .toList();

        DayAcc todayAcc = new DayAcc();
        stats.reservationsByDay(today, today).forEach(todayAcc::add);

        return new AdminOverviewView(contents, pending, totalUsers, newUsers, usersByRole, commentsByStatus,
                stats.countFavorites(), todayAcc.bookings, todayAcc.visitors);
    }

    /** 审核数量。默认最近 30 天（含今天）；只给 from 时取 from 起 30 天。 */
    public AuditStatsView auditStats(LocalDate from, LocalDate to) {
        LocalDate end = to != null ? to : (from != null ? from.plusDays(DEFAULT_DAYS - 1) : LocalDate.now());
        LocalDate start = from != null ? from : end.minusDays(DEFAULT_DAYS - 1);
        checkRange(start, end);
        LocalDateTime fromTime = start.atStartOfDay();
        LocalDateTime toTime = end.plusDays(1).atStartOfDay();

        Map<AuditAction, Long> actionTotals = new EnumMap<>(AuditAction.class);
        Map<ContentType, Map<AuditAction, Long>> byTypeAction = new EnumMap<>(ContentType.class);
        for (AuditTypeRow row : stats.auditsByTypeAndAction(fromTime, toTime)) {
            actionTotals.merge(row.action(), row.count(), Long::sum);
            byTypeAction.computeIfAbsent(row.type(), t -> new EnumMap<>(AuditAction.class))
                    .merge(row.action(), row.count(), Long::sum);
        }
        List<NamedCount> byAction = Arrays.stream(AuditAction.values())
                .map(a -> new NamedCount(a.name(), a.getLabel(), actionTotals.getOrDefault(a, 0L)))
                .toList();

        List<AuditStatsView.TypeStat> byType = new ArrayList<>();
        for (ContentType t : ContentType.values()) {
            Map<AuditAction, Long> m = byTypeAction.getOrDefault(t, Map.of());
            long approved = m.getOrDefault(AuditAction.APPROVE, 0L);
            long rejected = m.getOrDefault(AuditAction.REJECT, 0L);
            byType.add(new AuditStatsView.TypeStat(t, t.getLabel(),
                    stats.countInStatus(t, ContentStatus.PENDING),
                    m.getOrDefault(AuditAction.SUBMIT, 0L), approved, rejected,
                    m.getOrDefault(AuditAction.OFFLINE, 0L), rate(approved, approved + rejected)));
        }

        Map<LocalDate, Map<AuditAction, Long>> perDay = new HashMap<>();
        for (AuditDayRow row : stats.auditsByDay(fromTime, toTime)) {
            perDay.computeIfAbsent(row.date(), d -> new EnumMap<>(AuditAction.class))
                    .merge(row.action(), row.count(), Long::sum);
        }
        List<AuditStatsView.DailyStat> daily = new ArrayList<>();
        for (LocalDate d = start; !d.isAfter(end); d = d.plusDays(1)) {
            Map<AuditAction, Long> m = perDay.getOrDefault(d, Map.of());
            daily.add(new AuditStatsView.DailyStat(d,
                    m.getOrDefault(AuditAction.SUBMIT, 0L),
                    m.getOrDefault(AuditAction.APPROVE, 0L),
                    m.getOrDefault(AuditAction.REJECT, 0L),
                    m.getOrDefault(AuditAction.OFFLINE, 0L)));
        }
        return new AuditStatsView(start, end, byAction, byType, daily);
    }

    /**
     * 预约人数趋势（按参观日）。默认今天往前 22 天到往后 7 天，共 30 天，
     * 这样能同时看到已经约出去的未来名额；只给 from 时取 from 起 30 天。
     */
    public ReservationTrendView reservationTrend(LocalDate from, LocalDate to) {
        LocalDate today = LocalDate.now();
        LocalDate end = to != null ? to : (from != null ? from.plusDays(DEFAULT_DAYS - 1) : today.plusDays(7));
        LocalDate start = from != null ? from : end.minusDays(DEFAULT_DAYS - 1);
        checkRange(start, end);

        Map<LocalDate, DayAcc> days = new HashMap<>();
        for (ReservationDayRow row : stats.reservationsByDay(start, end)) {
            days.computeIfAbsent(row.date(), d -> new DayAcc()).add(row);
        }
        Map<LocalDate, SlotDayRow> slots = new HashMap<>();
        for (SlotDayRow row : stats.slotsByDay(start, end)) {
            slots.put(row.date(), row);
        }

        List<ReservationTrendView.DailyStat> daily = new ArrayList<>();
        DayAcc total = new DayAcc();
        for (LocalDate d = start; !d.isAfter(end); d = d.plusDays(1)) {
            DayAcc a = days.getOrDefault(d, new DayAcc());
            SlotDayRow s = slots.get(d);
            daily.add(new ReservationTrendView.DailyStat(d,
                    s == null ? 0 : s.slots(), s == null ? 0 : s.capacity(),
                    a.bookings, a.visitors, a.verifiedVisitors, a.cancelled));
            total.merge(a);
        }
        return new ReservationTrendView(start, end, total.bookings, total.visitors, total.verifiedVisitors,
                total.cancelled, daily);
    }

    // ---------- 工具 ----------

    private static ContentStatsView toContentStats(ContentType type, Map<ContentStatus, Long> counts) {
        List<NamedCount> byStatus = Arrays.stream(ContentStatus.values())
                .map(s -> new NamedCount(s.name(), s.getLabel(), counts.getOrDefault(s, 0L)))
                .toList();
        long total = byStatus.stream().mapToLong(NamedCount::count).sum();
        return new ContentStatsView(type, type.getLabel(), total, byStatus);
    }

    private static void checkRange(LocalDate start, LocalDate end) {
        if (start.isAfter(end)) {
            throw BusinessException.badRequest("开始日期不能晚于结束日期");
        }
        if (ChronoUnit.DAYS.between(start, end) + 1 > MAX_DAYS) {
            throw BusinessException.badRequest("统计区间最长 " + MAX_DAYS + " 天");
        }
    }

    /** 保留三位小数；分母为 0 时返回 null（前端显示“—”）。 */
    private static Double rate(long part, long total) {
        return total == 0 ? null : Math.round(part * 1000.0 / total) / 1000.0;
    }

    /** 累加一个参观日各状态的预约。已取消的只计条数，不计入有效预约数和人数。 */
    private static final class DayAcc {
        long bookings;
        long visitors;
        long verifiedVisitors;
        long cancelled;

        void add(ReservationDayRow row) {
            if (row.status() == ReservationStatus.CANCELLED) {
                cancelled += row.bookings();
                return;
            }
            bookings += row.bookings();
            visitors += row.visitors();
            if (row.status() == ReservationStatus.VERIFIED) {
                verifiedVisitors += row.visitors();
            }
        }

        void merge(DayAcc other) {
            bookings += other.bookings;
            visitors += other.visitors;
            verifiedVisitors += other.verifiedVisitors;
            cancelled += other.cancelled;
        }
    }
}
