package com.heritage.museum.dto;

import java.util.List;

/**
 * 后台看板总览。
 *
 * @param contents         三类内容各状态数量
 * @param pendingAudits    当前待审核总数
 * @param newUsers7d       最近 7 天（含今天）新注册的账号数
 * @param todayBookings    今天参观日的有效预约数（不含已取消）
 * @param todayVisitors    今天参观日的预约人数（不含已取消）
 */
public record AdminOverviewView(
        List<ContentStatsView> contents,
        long pendingAudits,
        long totalUsers,
        long newUsers7d,
        List<NamedCount> usersByRole,
        List<NamedCount> commentsByStatus,
        long favorites,
        long todayBookings,
        long todayVisitors) {
}
