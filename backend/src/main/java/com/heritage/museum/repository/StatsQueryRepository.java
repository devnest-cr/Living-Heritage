package com.heritage.museum.repository;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Repository;

import com.heritage.museum.dto.NamedCount;
import com.heritage.museum.entity.AuditAction;
import com.heritage.museum.entity.CommentStatus;
import com.heritage.museum.entity.ContentStatus;
import com.heritage.museum.entity.ContentType;
import com.heritage.museum.entity.HeritageLevel;
import com.heritage.museum.entity.ReservationStatus;
import com.heritage.museum.entity.Role;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;

/**
 * 统计用的聚合查询：只做 count / sum / group by，不加载实体。
 * JPQL 里拼接的实体名只来自 {@link #entityName(ContentType)} 的常量，不拼接任何外部输入。
 */
@Repository
public class StatsQueryRepository {

    @PersistenceContext
    private EntityManager em;

    public record RankingRow(Long id, String name, long viewCount) {
    }

    public record AuditTypeRow(ContentType type, AuditAction action, long count) {
    }

    public record AuditDayRow(LocalDate date, AuditAction action, long count) {
    }

    /** 一个参观日、一种预约状态的预约条数和人数。 */
    public record ReservationDayRow(LocalDate date, ReservationStatus status, long bookings, long visitors) {
    }

    public record SlotDayRow(LocalDate date, long slots, long capacity) {
    }

    private static String entityName(ContentType type) {
        return switch (type) {
            case ITEM -> "HeritageItem";
            case INHERITOR -> "Inheritor";
            case EXHIBITION -> "Exhibition";
        };
    }

    // ---------- 内容 ----------

    public Map<ContentStatus, Long> countByStatus(ContentType type) {
        return toEnumMap(ContentStatus.class, em.createQuery(
                "select e.status, count(e) from " + entityName(type) + " e group by e.status", Object[].class)
                .getResultList());
    }

    public long countInStatus(ContentType type, ContentStatus status) {
        return em.createQuery("select count(e) from " + entityName(type) + " e where e.status = :status",
                Long.class)
                .setParameter("status", status)
                .getSingleResult();
    }

    /** 返回 [数量, 浏览量合计]。 */
    public long[] countAndViews(ContentType type, ContentStatus status) {
        Object[] r = em.createQuery("select count(e), coalesce(sum(e.viewCount), 0) from " + entityName(type)
                + " e where e.status = :status", Object[].class)
                .setParameter("status", status)
                .getSingleResult();
        return new long[] {toLong(r[0]), toLong(r[1])};
    }

    public List<RankingRow> topViewed(ContentType type, ContentStatus status, int limit) {
        return em.createQuery("select e.id, e.name, e.viewCount from " + entityName(type)
                + " e where e.status = :status order by e.viewCount desc, e.id desc", Object[].class)
                .setParameter("status", status)
                .setMaxResults(limit)
                .getResultList().stream()
                .map(r -> new RankingRow((Long) r[0], (String) r[1], toLong(r[2])))
                .toList();
    }

    public List<NamedCount> itemsByCategory(ContentStatus status) {
        return em.createQuery("select c.id, c.name, count(i) from HeritageItem i join i.category c "
                + "where i.status = :status group by c.id, c.name order by count(i) desc, c.id", Object[].class)
                .setParameter("status", status)
                .getResultList().stream()
                .map(r -> new NamedCount(String.valueOf(r[0]), (String) r[1], toLong(r[2])))
                .toList();
    }

    public Map<HeritageLevel, Long> itemsByLevel(ContentStatus status) {
        return toEnumMap(HeritageLevel.class, em.createQuery("select i.level, count(i) from HeritageItem i "
                + "where i.status = :status and i.level is not null group by i.level", Object[].class)
                .setParameter("status", status)
                .getResultList());
    }

    public List<NamedCount> itemsByRegion(ContentStatus status, int limit) {
        return em.createQuery("select i.region, count(i) from HeritageItem i where i.status = :status "
                + "and i.region is not null and i.region <> '' group by i.region order by count(i) desc, i.region",
                Object[].class)
                .setParameter("status", status)
                .setMaxResults(limit)
                .getResultList().stream()
                .map(r -> new NamedCount((String) r[0], (String) r[0], toLong(r[1])))
                .toList();
    }

    // ---------- 审核 ----------

    /** 区间为 [from, to)。 */
    public List<AuditTypeRow> auditsByTypeAndAction(LocalDateTime from, LocalDateTime to) {
        return em.createQuery("select a.contentType, a.action, count(a) from AuditLog a "
                + "where a.createdAt >= :from and a.createdAt < :to group by a.contentType, a.action", Object[].class)
                .setParameter("from", from)
                .setParameter("to", to)
                .getResultList().stream()
                .map(r -> new AuditTypeRow((ContentType) r[0], (AuditAction) r[1], toLong(r[2])))
                .toList();
    }

    /** 区间为 [from, to)，按操作日期分组。 */
    public List<AuditDayRow> auditsByDay(LocalDateTime from, LocalDateTime to) {
        return em.createQuery("select cast(a.createdAt as LocalDate), a.action, count(a) from AuditLog a "
                + "where a.createdAt >= :from and a.createdAt < :to "
                + "group by cast(a.createdAt as LocalDate), a.action", Object[].class)
                .setParameter("from", from)
                .setParameter("to", to)
                .getResultList().stream()
                .map(r -> new AuditDayRow(toLocalDate(r[0]), (AuditAction) r[1], toLong(r[2])))
                .toList();
    }

    // ---------- 预约 ----------

    /** 参观日在 [from, to] 内的预约，按参观日和状态分组。 */
    public List<ReservationDayRow> reservationsByDay(LocalDate from, LocalDate to) {
        return em.createQuery("select s.visitDate, r.status, count(r), coalesce(sum(r.visitors), 0) "
                + "from Reservation r join r.slot s where s.visitDate between :from and :to "
                + "group by s.visitDate, r.status", Object[].class)
                .setParameter("from", from)
                .setParameter("to", to)
                .getResultList().stream()
                .map(r -> new ReservationDayRow(toLocalDate(r[0]), (ReservationStatus) r[1],
                        toLong(r[2]), toLong(r[3])))
                .toList();
    }

    public List<SlotDayRow> slotsByDay(LocalDate from, LocalDate to) {
        return em.createQuery("select s.visitDate, count(s), coalesce(sum(s.capacity), 0) from VisitSlot s "
                + "where s.visitDate between :from and :to group by s.visitDate", Object[].class)
                .setParameter("from", from)
                .setParameter("to", to)
                .getResultList().stream()
                .map(r -> new SlotDayRow(toLocalDate(r[0]), toLong(r[1]), toLong(r[2])))
                .toList();
    }

    // ---------- 用户与互动 ----------

    public Map<Role, Long> usersByRole() {
        return toEnumMap(Role.class, em.createQuery("select u.role, count(u) from User u group by u.role",
                Object[].class).getResultList());
    }

    public long usersCreatedSince(LocalDateTime from) {
        return em.createQuery("select count(u) from User u where u.createdAt >= :from", Long.class)
                .setParameter("from", from)
                .getSingleResult();
    }

    public Map<CommentStatus, Long> commentsByStatus() {
        return toEnumMap(CommentStatus.class, em.createQuery(
                "select c.status, count(c) from Comment c group by c.status", Object[].class).getResultList());
    }

    public long countFavorites() {
        return em.createQuery("select count(f) from Favorite f", Long.class).getSingleResult();
    }

    // ---------- 工具 ----------

    private static <E extends Enum<E>> Map<E, Long> toEnumMap(Class<E> enumType, List<Object[]> rows) {
        Map<E, Long> map = new EnumMap<>(enumType);
        for (Object[] r : rows) {
            if (r[0] != null) {
                map.put(enumType.cast(r[0]), toLong(r[1]));
            }
        }
        return map;
    }

    private static long toLong(Object o) {
        return o == null ? 0L : ((Number) o).longValue();
    }

    private static LocalDate toLocalDate(Object o) {
        return switch (o) {
            case LocalDate d -> d;
            case LocalDateTime t -> t.toLocalDate();
            case java.sql.Date d -> d.toLocalDate();
            default -> throw new IllegalStateException("无法识别的日期类型：" + o.getClass().getName());
        };
    }
}
