'use client';

import { useCallback, useEffect, useState } from 'react';
import BarChart from '@/components/charts/BarChart';
import { toast } from '@/components/Toast';
import {
  AdminOverviewView,
  AuditStatsView,
  ReservationTrendView,
} from '@/lib/types';
import { formatNumber } from '@/lib/utils';
import {
  getAdminOverview,
  getAuditStats,
  getReservationTrend,
} from '@/services/admin';
import styles from '../admin.module.css';

const CHART_COLORS = {
  pending: '#c98a2e',
  primary: '#b5322a',
  ok: '#2f7d54',
  err: '#8c2f26',
  gray: '#8b7f72',
  blue: '#2f5f9e',
};

export default function AdminStatsPage() {
  const [overview, setOverview] = useState<AdminOverviewView | null>(null);
  const [auditStats, setAuditStats] = useState<AuditStatsView | null>(null);
  const [trend, setTrend] = useState<ReservationTrendView | null>(null);
  const [loading, setLoading] = useState(true);

  const [auditFrom, setAuditFrom] = useState('');
  const [auditTo, setAuditTo] = useState('');
  const [auditLoading, setAuditLoading] = useState(false);

  const [resFrom, setResFrom] = useState('');
  const [resTo, setResTo] = useState('');
  const [resLoading, setResLoading] = useState(false);

  const loadAll = useCallback(async () => {
    setLoading(true);
    try {
      const [ov, audit, res] = await Promise.all([
        getAdminOverview(),
        getAuditStats(),
        getReservationTrend(),
      ]);
      setOverview(ov);
      setAuditStats(audit);
      setAuditFrom(audit.from);
      setAuditTo(audit.to);
      setTrend(res);
      setResFrom(res.from);
      setResTo(res.to);
    } catch (err) {
      toast.error(err instanceof Error ? err.message : '统计数据加载失败');
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    queueMicrotask(() => {
      void loadAll();
    });
  }, [loadAll]);

  const queryAudit = async () => {
    if (!auditFrom || !auditTo) {
      toast.error('请选择完整日期范围');
      return;
    }
    if (auditFrom > auditTo) {
      toast.error('结束日期不能早于开始日期');
      return;
    }
    setAuditLoading(true);
    try {
      setAuditStats(await getAuditStats({ from: auditFrom, to: auditTo }));
    } catch (err) {
      toast.error(err instanceof Error ? err.message : '审核统计加载失败');
    } finally {
      setAuditLoading(false);
    }
  };

  const queryTrend = async () => {
    if (!resFrom || !resTo) {
      toast.error('请选择完整日期范围');
      return;
    }
    if (resFrom > resTo) {
      toast.error('结束日期不能早于开始日期');
      return;
    }
    setResLoading(true);
    try {
      setTrend(await getReservationTrend({ from: resFrom, to: resTo }));
    } catch (err) {
      toast.error(err instanceof Error ? err.message : '预约统计加载失败');
    } finally {
      setResLoading(false);
    }
  };

  if (loading) {
    return (
      <div className="loading-block">
        <span className="spinner" />
        数据统计加载中…
      </div>
    );
  }

  return (
    <div>
      <div className={styles.head}>
        <div>
          <h1 className={styles.title}>数据统计</h1>
          <div className={styles.subtitle}>
            展馆运营总览、审核效率与预约趋势；日期区间两端均包含，最长 366 天
          </div>
        </div>
        <div className={styles.actions}>
          <button className="btn btn-outline btn-sm" onClick={loadAll}>
            刷新全部
          </button>
        </div>
      </div>

      {overview && (
        <>
          <div className={styles.statsGrid}>
            <div className={`${styles.statCard} ${styles.statPrimary}`}>
              <div className={styles.statLabel}>待审核内容</div>
              <div className={styles.statValue}>{formatNumber(overview.pendingAudits)}</div>
              <div className={styles.statHint}>三类内容当前待审总数</div>
            </div>
            <div className={`${styles.statCard} ${styles.statGold}`}>
              <div className={styles.statLabel}>注册用户</div>
              <div className={styles.statValue}>{formatNumber(overview.totalUsers)}</div>
              <div className={styles.statHint}>近 7 天新增 {overview.newUsers7d} 人</div>
            </div>
            <div className={`${styles.statCard} ${styles.statOk}`}>
              <div className={styles.statLabel}>今日预约</div>
              <div className={styles.statValue}>
                {formatNumber(overview.todayBookings)}
                <small>单</small>
              </div>
              <div className={styles.statHint}>今日参观人数 {overview.todayVisitors} 人</div>
            </div>
            <div className={styles.statCard}>
              <div className={styles.statLabel}>收藏总数</div>
              <div className={styles.statValue}>{formatNumber(overview.favorites)}</div>
              <div className={styles.statHint}>全部用户收藏记录数</div>
            </div>
          </div>

          <div className={styles.twoCol}>
            <div className={styles.panel}>
              <div className={styles.panelHead}>
                <h2 className={styles.panelTitle}>内容状态概览</h2>
              </div>
              {overview.contents.map((c) => (
                <div key={c.type} className={styles.contentStat} style={{ marginBottom: 10 }}>
                  <div className={styles.contentStatHead}>
                    <span className={styles.contentStatName}>{c.typeLabel}</span>
                    <span className={styles.contentStatTotal}>{c.total}</span>
                  </div>
                  <div className="flex flex-wrap" style={{ gap: 6 }}>
                    {c.byStatus.map((s) => (
                      <span key={s.key} className={`badge badge-${s.key.toLowerCase()}`}>
                        {s.label} {s.count}
                      </span>
                    ))}
                  </div>
                </div>
              ))}
            </div>

            <div className={styles.panel}>
              <div className={styles.panelHead}>
                <h2 className={styles.panelTitle}>用户角色与评论状态</h2>
              </div>
              <div className={styles.barList}>
                {overview.usersByRole.map((r) => {
                  const max = Math.max(1, ...overview.usersByRole.map((x) => x.count));
                  return (
                    <div
                      key={r.key}
                      className={styles.barRow}
                      style={{ gridTemplateColumns: '84px 1fr 44px' }}
                    >
                      <span>{r.label}</span>
                      <div className={styles.barTrack}>
                        <div
                          className={styles.barFill}
                          style={{ width: `${Math.max(4, (r.count / max) * 100)}%` }}
                        />
                      </div>
                      <span className={styles.barCount}>{r.count}</span>
                    </div>
                  );
                })}
              </div>
              <div className="divider" />
              <div className={styles.barList}>
                {overview.commentsByStatus.map((c) => {
                  const max = Math.max(1, ...overview.commentsByStatus.map((x) => x.count));
                  return (
                    <div
                      key={c.key}
                      className={styles.barRow}
                      style={{ gridTemplateColumns: '84px 1fr 44px' }}
                    >
                      <span>{c.label}</span>
                      <div className={styles.barTrack}>
                        <div
                          className={styles.barFill}
                          style={{ width: `${Math.max(4, (c.count / max) * 100)}%` }}
                        />
                      </div>
                      <span className={styles.barCount}>{c.count}</span>
                    </div>
                  );
                })}
              </div>
            </div>
          </div>
        </>
      )}

      {/* 审核统计 */}
      <div className={styles.panel}>
        <div className={styles.panelHead}>
          <div>
            <h2 className={styles.panelTitle}>审核统计</h2>
            {auditStats && (
              <div className={styles.panelMeta}>
                统计区间：{auditStats.from} 至 {auditStats.to}
              </div>
            )}
          </div>
          <div className="flex flex-wrap">
            <input
              className="input"
              style={{ width: 'auto' }}
              type="date"
              value={auditFrom}
              onChange={(e) => setAuditFrom(e.target.value)}
            />
            <span className="text-muted">至</span>
            <input
              className="input"
              style={{ width: 'auto' }}
              type="date"
              value={auditTo}
              onChange={(e) => setAuditTo(e.target.value)}
            />
            <button
              className="btn btn-primary btn-sm"
              onClick={queryAudit}
              disabled={auditLoading}
            >
              {auditLoading ? '查询中…' : '查询'}
            </button>
          </div>
        </div>

        {auditStats && (
          <>
            <div className={styles.threeCol} style={{ marginBottom: 16 }}>
              {auditStats.byType.map((t) => (
                <div key={t.type} className={styles.contentStat}>
                  <div className={styles.contentStatHead}>
                    <span className={styles.contentStatName}>{t.typeLabel}</span>
                    <span className="badge badge-pending">当前待审 {t.pending}</span>
                  </div>
                  <div className={styles.barList}>
                    <div className={styles.metaRow}>
                      <span className={styles.metaLabel}>提交</span>
                      <strong>{t.submitted}</strong>
                    </div>
                    <div className={styles.metaRow}>
                      <span className={styles.metaLabel}>通过</span>
                      <strong style={{ color: 'var(--ok)' }}>{t.approved}</strong>
                    </div>
                    <div className={styles.metaRow}>
                      <span className={styles.metaLabel}>驳回</span>
                      <strong style={{ color: 'var(--err)' }}>{t.rejected}</strong>
                    </div>
                    <div className={styles.metaRow}>
                      <span className={styles.metaLabel}>下架</span>
                      <strong>{t.offline}</strong>
                    </div>
                    <div className={styles.metaRow}>
                      <span className={styles.metaLabel}>通过率</span>
                      <strong>
                        {t.approvalRate === null
                          ? '—'
                          : `${(t.approvalRate * 100).toFixed(1)}%`}
                      </strong>
                    </div>
                  </div>
                </div>
              ))}
            </div>

            <div className="flex flex-wrap mb-12" style={{ gap: 10 }}>
              {auditStats.byAction.map((a) => (
                <span key={a.key} className="badge badge-gold" style={{ fontSize: 13, padding: '4px 12px' }}>
                  {a.label}：{a.count}
                </span>
              ))}
            </div>

            <div className="table-wrap" style={{ border: 'none', boxShadow: 'none', padding: 0 }}>
              <BarChart
                labels={auditStats.daily.map((d) => d.date.slice(5))}
                series={[
                  {
                    name: '提交',
                    color: CHART_COLORS.pending,
                    values: auditStats.daily.map((d) => d.submitted),
                  },
                  {
                    name: '通过',
                    color: CHART_COLORS.ok,
                    values: auditStats.daily.map((d) => d.approved),
                  },
                  {
                    name: '驳回',
                    color: CHART_COLORS.primary,
                    values: auditStats.daily.map((d) => d.rejected),
                  },
                  {
                    name: '下架',
                    color: CHART_COLORS.gray,
                    values: auditStats.daily.map((d) => d.offline),
                  },
                ]}
              />
            </div>
          </>
        )}
      </div>

      {/* 预约趋势 */}
      <div className={styles.panel}>
        <div className={styles.panelHead}>
          <div>
            <h2 className={styles.panelTitle}>预约趋势</h2>
            {trend && (
              <div className={styles.panelMeta}>
                统计区间：{trend.from} 至 {trend.to}
              </div>
            )}
          </div>
          <div className="flex flex-wrap">
            <input
              className="input"
              style={{ width: 'auto' }}
              type="date"
              value={resFrom}
              onChange={(e) => setResFrom(e.target.value)}
            />
            <span className="text-muted">至</span>
            <input
              className="input"
              style={{ width: 'auto' }}
              type="date"
              value={resTo}
              onChange={(e) => setResTo(e.target.value)}
            />
            <button
              className="btn btn-primary btn-sm"
              onClick={queryTrend}
              disabled={resLoading}
            >
              {resLoading ? '查询中…' : '查询'}
            </button>
          </div>
        </div>

        {trend && (
          <>
            <div className={styles.statsGrid}>
              <div className={styles.statCard}>
                <div className={styles.statLabel}>区间预约单数</div>
                <div className={styles.statValue}>{formatNumber(trend.bookings)}</div>
                <div className={styles.statHint}>含已取消 {trend.cancelledBookings} 单</div>
              </div>
              <div className={styles.statCard}>
                <div className={styles.statLabel}>区间参观人数</div>
                <div className={styles.statValue}>{formatNumber(trend.visitors)}</div>
                <div className={styles.statHint}>不含已取消</div>
              </div>
              <div className={`${styles.statCard} ${styles.statOk}`}>
                <div className={styles.statLabel}>实际到场人数</div>
                <div className={styles.statValue}>{formatNumber(trend.verifiedVisitors)}</div>
                <div className={styles.statHint}>
                  核销率{' '}
                  {trend.visitors > 0
                    ? `${((trend.verifiedVisitors / trend.visitors) * 100).toFixed(1)}%`
                    : '—'}
                </div>
              </div>
              <div className={styles.statCard}>
                <div className={styles.statLabel}>取消预约</div>
                <div className={styles.statValue}>{formatNumber(trend.cancelledBookings)}</div>
                <div className={styles.statHint}>
                  取消率{' '}
                  {trend.bookings + trend.cancelledBookings > 0
                    ? `${(
                        (trend.cancelledBookings / (trend.bookings + trend.cancelledBookings)) *
                        100
                      ).toFixed(1)}%`
                    : '—'}
                </div>
              </div>
            </div>

            <BarChart
              labels={trend.daily.map((d) => d.date.slice(5))}
              series={[
                {
                  name: '预约单数',
                  color: CHART_COLORS.primary,
                  values: trend.daily.map((d) => d.bookings),
                },
                {
                  name: '参观人数',
                  color: CHART_COLORS.pending,
                  values: trend.daily.map((d) => d.visitors),
                },
                {
                  name: '实际到场',
                  color: CHART_COLORS.ok,
                  values: trend.daily.map((d) => d.verifiedVisitors),
                },
                {
                  name: '取消单数',
                  color: CHART_COLORS.gray,
                  values: trend.daily.map((d) => d.cancelledBookings),
                },
              ]}
            />

            <div className="table-wrap mt-16">
              <table className="data-table" style={{ minWidth: 640 }}>
                <thead>
                  <tr>
                    <th>日期</th>
                    <th>时段数</th>
                    <th>总名额</th>
                    <th>预约单数</th>
                    <th>参观人数</th>
                    <th>实际到场</th>
                    <th>取消单数</th>
                  </tr>
                </thead>
                <tbody>
                  {trend.daily
                    .filter(
                      (d) =>
                        d.slots > 0 ||
                        d.bookings > 0 ||
                        d.cancelledBookings > 0
                    )
                    .slice(-14)
                    .reverse()
                    .map((d) => (
                      <tr key={d.date}>
                        <td style={{ fontWeight: 600 }}>{d.date}</td>
                        <td>{d.slots}</td>
                        <td>{d.capacity}</td>
                        <td>{d.bookings}</td>
                        <td>{d.visitors}</td>
                        <td style={{ color: 'var(--ok)', fontWeight: 600 }}>
                          {d.verifiedVisitors}
                        </td>
                        <td>{d.cancelledBookings}</td>
                      </tr>
                    ))}
                  {trend.daily.every(
                    (d) => d.slots === 0 && d.bookings === 0 && d.cancelledBookings === 0
                  ) && (
                    <tr>
                      <td colSpan={7} style={{ textAlign: 'center', color: 'var(--ink-3)', padding: 24 }}>
                        区间内暂无预约数据
                      </td>
                    </tr>
                  )}
                </tbody>
              </table>
            </div>
          </>
        )}
      </div>
    </div>
  );
}
