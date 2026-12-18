package com.heritage.museum.dto;

import java.time.LocalDate;
import java.util.List;

import com.heritage.museum.entity.ContentType;

/**
 * 审核数量统计（区间为 [from, to]，按审核日志的操作时间）。
 */
public record AuditStatsView(LocalDate from, LocalDate to, List<NamedCount> byAction,
        List<TypeStat> byType, List<DailyStat> daily) {

    /**
     * 某类内容在区间内的审核情况。pending 是当前待审数量，不受区间影响；
     * approvalRate = 通过 / (通过 + 驳回)，区间内没有审核结论时为 null。
     */
    public record TypeStat(ContentType type, String typeLabel, long pending, long submitted,
            long approved, long rejected, long offline, Double approvalRate) {
    }

    /** 每天的审核操作次数，区间内每天都有一行。 */
    public record DailyStat(LocalDate date, long submitted, long approved, long rejected, long offline) {
    }
}
