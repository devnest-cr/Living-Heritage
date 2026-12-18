'use client';

import Link from 'next/link';
import { useEffect, useState } from 'react';
import { getCurrentUser } from '@/lib/auth';
import {
  AdminOverviewView,
  AuditTaskView,
  ContentType,
  Role,
  UserInfo,
} from '@/lib/types';
import {
  CONTENT_STATUS_LABELS,
  formatNumber,
  statusBadgeClass,
} from '@/lib/utils';
import {
  getAdminOverview,
  getPendingAudits,
} from '@/services/admin';
import { toast } from '@/components/Toast';
import styles from './admin.module.css';

const CONTENT_LINKS: { type: ContentType; label: string; href: string }[] = [
  { type: 'ITEM', label: '展品', href: '/admin/items' },
  { type: 'INHERITOR', label: '传承人', href: '/admin/inheritors' },
  { type: 'EXHIBITION', label: '展览', href: '/admin/exhibitions' },
];

export default function AdminHomePage() {
  const [user, setUser] = useState<UserInfo | null>(null);
  const [overview, setOverview] = useState<AdminOverviewView | null>(null);
  const [loading, setLoading] = useState(true);
  const [pending, setPending] = useState<Record<ContentType, number>>({
    ITEM: 0,
    INHERITOR: 0,
    EXHIBITION: 0,
  });
  const [pendingTasks, setPendingTasks] = useState<AuditTaskView[]>([]);

  useEffect(() => {
    queueMicrotask(() => {
      const current = getCurrentUser();
      setUser(current);
      if (!current) return;
      if (current.role === 'ADMIN') {
        getAdminOverview()
          .then(setOverview)
          .catch((err) => toast.error(err instanceof Error ? err.message : '统计数据加载失败'))
          .finally(() => setLoading(false));
      } else if (current.role === 'AUDITOR') {
        Promise.all(
          CONTENT_LINKS.map((c) =>
            getPendingAudits({ type: c.type, page: 1, size: 5 })
              .then((res) => ({ type: c.type, total: res.total, records: res.records }))
              .catch(() => ({ type: c.type, total: 0, records: [] as AuditTaskView[] }))
          )
        )
          .then((results) => {
            const map: Record<ContentType, number> = { ITEM: 0, INHERITOR: 0, EXHIBITION: 0 };
            const all: AuditTaskView[] = [];
            results.forEach((r) => {
              map[r.type] = r.total;
              all.push(...r.records);
            });
            setPending(map);
            all.sort((a, b) => b.submittedAt.localeCompare(a.submittedAt));
            setPendingTasks(all.slice(0, 8));
          })
          .finally(() => setLoading(false));
      } else {
        setLoading(false);
      }
    });
  }, []);

  if (!user) return null;

  const role = user.role as Role;

  return (
    <div>
      <div className={styles.head}>
        <div>
          <h1 className={styles.title}>工作台</h1>
          <div className={styles.subtitle}>
            你好，{user.nickname || user.username}（{user.roleLabel}）
            {role === 'EDITOR' && '，在这里管理你创建的展品、传承人与展览。'}
            {role === 'AUDITOR' && '，待审核内容都在审核台等待你的处理。'}
            {role === 'ADMIN' && '，以下是展馆的实时运营概览。'}
          </div>
        </div>
        <div className={styles.actions}>
          {role === 'EDITOR' && (
            <>
              <Link href="/admin/items/create" className="btn btn-primary btn-sm">
                ＋ 新建展品
              </Link>
              <Link href="/admin/inheritors/create" className="btn btn-outline btn-sm">
                ＋ 新建传承人
              </Link>
              <Link href="/admin/exhibitions/create" className="btn btn-outline btn-sm">
                ＋ 新建展览
              </Link>
            </>
          )}
          {(role === 'AUDITOR' || role === 'ADMIN') && (
            <Link href="/admin/audits" className="btn btn-primary btn-sm">
              前往审核台
            </Link>
          )}
        </div>
      </div>

      {role === 'ADMIN' &&
        (loading ? (
          <div className="loading-block">
            <span className="spinner" />
            数据加载中…
          </div>
        ) : overview ? (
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
                <div className={styles.statHint}>今日预计到馆 {overview.todayVisitors} 人</div>
              </div>
              <div className={styles.statCard}>
                <div className={styles.statLabel}>用户收藏总数</div>
                <div className={styles.statValue}>{formatNumber(overview.favorites)}</div>
                <div className={styles.statHint}>全部用户收藏记录数</div>
              </div>
            </div>

            <div className={styles.twoCol}>
              <div className={styles.panel}>
                <div className={styles.panelHead}>
                  <h2 className={styles.panelTitle}>内容状态分布</h2>
                  <Link href="/admin/items" className="btn-link text-sm">
                    内容管理 →
                  </Link>
                </div>
                {overview.contents.map((c) => {
                  const max = Math.max(1, ...c.byStatus.map((s) => s.count));
                  const link = CONTENT_LINKS.find((l) => l.type === c.type);
                  return (
                    <div key={c.type} className={styles.contentStat} style={{ marginBottom: 12 }}>
                      <div className={styles.contentStatHead}>
                        <Link href={link?.href || '/admin/items'} className={styles.contentStatName}>
                          {c.typeLabel} · 共 {c.total} 条
                        </Link>
                        <span className={styles.contentStatTotal}>{c.total}</span>
                      </div>
                      <div className={styles.barList}>
                        {c.byStatus.map((s) => (
                          <div key={s.key} className={styles.barRow}>
                            <span>
                              <span
                                className={`badge ${statusBadgeClass(s.key)}`}
                                style={{ fontSize: 11, padding: '0 7px' }}
                              >
                                {s.label || CONTENT_STATUS_LABELS[s.key as keyof typeof CONTENT_STATUS_LABELS]}
                              </span>
                            </span>
                            <div className={styles.barTrack}>
                              <div
                                className={styles.barFill}
                                style={{ width: `${s.count === 0 ? 0 : Math.max(4, (s.count / max) * 100)}%` }}
                              />
                            </div>
                            <span className={styles.barCount}>{s.count}</span>
                          </div>
                        ))}
                      </div>
                    </div>
                  );
                })}
              </div>

              <div>
                <div className={styles.panel}>
                  <div className={styles.panelHead}>
                    <h2 className={styles.panelTitle}>用户角色构成</h2>
                    <Link href="/admin/users" className="btn-link text-sm">
                      用户管理 →
                    </Link>
                  </div>
                  <div className={styles.barList}>
                    {overview.usersByRole.map((r) => {
                      const max = Math.max(1, ...overview.usersByRole.map((x) => x.count));
                      return (
                        <div key={r.key} className={styles.barRow} style={{ gridTemplateColumns: '74px 1fr 44px' }}>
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
                </div>
                <div className={styles.panel}>
                  <div className={styles.panelHead}>
                    <h2 className={styles.panelTitle}>评论与内容运营</h2>
                    <Link href="/admin/stats" className="btn-link text-sm">
                      数据统计 →
                    </Link>
                  </div>
                  <div className={styles.barList}>
                    {overview.commentsByStatus.map((c) => (
                      <div key={c.key} className={styles.metaRow}>
                        <span>{c.label}</span>
                        <strong>{c.count}</strong>
                      </div>
                    ))}
                  </div>
                  <div className="divider" />
                  <div className={styles.barList}>
                    {CONTENT_LINKS.map((c) => (
                      <Link
                        key={c.type}
                        href={c.href}
                        className={styles.metaRow}
                        style={{ color: 'var(--ink-2)' }}
                      >
                        <span>{c.label}管理</span>
                        <span>进入 →</span>
                      </Link>
                    ))}
                  </div>
                </div>
              </div>
            </div>
          </>
        ) : (
          <div className="empty">统计数据加载失败</div>
        ))}

      {role === 'AUDITOR' &&
        (loading ? (
          <div className="loading-block">
            <span className="spinner" />
            待审核数据加载中…
          </div>
        ) : (
          <>
            <div className={styles.statsGrid}>
              {CONTENT_LINKS.map((c) => (
                <div key={c.type} className={`${styles.statCard} ${styles.statPrimary}`}>
                  <div className={styles.statLabel}>{c.label}待审核</div>
                  <div className={styles.statValue}>{pending[c.type]}</div>
                  <div className={styles.statHint}>
                    <Link href="/admin/audits" className="btn-link text-sm">
                      去审核 →
                    </Link>
                  </div>
                </div>
              ))}
            </div>
            <div className={styles.panel}>
              <div className={styles.panelHead}>
                <h2 className={styles.panelTitle}>最近提交的待审核内容</h2>
                <Link href="/admin/audits" className="btn btn-outline btn-sm">
                  全部待审核
                </Link>
              </div>
              {pendingTasks.length === 0 ? (
                <div className={styles.empty}>当前没有待审核内容</div>
              ) : (
                <div className="table-wrap" style={{ border: 'none', boxShadow: 'none' }}>
                  <table className="data-table">
                    <thead>
                      <tr>
                        <th>名称</th>
                        <th>类型</th>
                        <th>提交人</th>
                        <th>提交时间</th>
                        <th>操作</th>
                      </tr>
                    </thead>
                    <tbody>
                      {pendingTasks.map((t) => (
                        <tr key={`${t.type}-${t.contentId}`}>
                          <td>
                            {t.name}
                            {t.republish && (
                              <span className="badge badge-gold" style={{ marginLeft: 6 }}>
                                重新提交
                              </span>
                            )}
                          </td>
                          <td>{t.typeLabel}</td>
                          <td>{t.creatorName}</td>
                          <td>{t.submittedAt?.replace('T', ' ').slice(0, 16)}</td>
                          <td>
                            <Link href="/admin/audits" className="btn btn-outline btn-sm">
                              去审核
                            </Link>
                          </td>
                        </tr>
                      ))}
                    </tbody>
                  </table>
                </div>
              )}
            </div>
          </>
        ))}

      {role === 'EDITOR' && (
        <>
          <div className={styles.panel}>
            <div className={styles.panelHead}>
              <h2 className={styles.panelTitle}>内容创作快捷入口</h2>
            </div>
            <div className={styles.threeCol}>
              {CONTENT_LINKS.map((c) => (
                <div key={c.type} className={styles.contentStat}>
                  <div className={styles.contentStatName} style={{ marginBottom: 8 }}>
                    {c.label}管理
                  </div>
                  <p className="text-sm text-muted mb-12">
                    新建{c.label}草稿、完善资料并提交审核；只能编辑自己创建的内容。
                  </p>
                  <div className="flex">
                    <Link href={c.href} className="btn btn-outline btn-sm">
                      管理{c.label}
                    </Link>
                    <Link href={`${c.href}/create`} className="btn btn-primary btn-sm">
                      ＋ 新建{c.label}
                    </Link>
                  </div>
                </div>
              ))}
              <div className={styles.contentStat}>
                <div className={styles.contentStatName} style={{ marginBottom: 8 }}>
                  媒体库
                </div>
                <p className="text-sm text-muted mb-12">
                  上传图片、音频、视频（分片上传，支持秒传与断点续传），在内容编辑页中插入媒体。
                </p>
                <Link href="/admin/media" className="btn btn-outline btn-sm">
                  进入媒体库
                </Link>
              </div>
            </div>
          </div>
          <div className="alert alert-info">
            内容流转流程：草稿 → 提交审核 → 待审核 → 审核通过后发布；被驳回或下架的内容修改保存后会回到草稿，可再次提交。
          </div>
        </>
      )}
    </div>
  );
}
