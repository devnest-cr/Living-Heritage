'use client';

import Link from 'next/link';
import { useCallback, useEffect, useState } from 'react';
import { confirmDialog } from '@/components/Confirm';
import Modal from '@/components/Modal';
import Pagination from '@/components/Pagination';
import StatusBadge from '@/components/StatusBadge';
import { toast } from '@/components/Toast';
import { getCurrentUser } from '@/lib/auth';
import {
  AdminInheritorView,
  ContentStatus,
  HeritageLevel,
  PageResult,
  Role,
} from '@/lib/types';
import {
  CONTENT_STATUS_LABELS,
  CONTENT_STATUS_OPTIONS,
  HERITAGE_LEVEL_LABELS,
  HERITAGE_LEVEL_OPTIONS,
  formatDateTime,
  levelBadgeClass,
} from '@/lib/utils';
import {
  deleteAdminContent,
  getAdminInheritors,
  offlineAdminContent,
  submitAdminContent,
} from '@/services/admin';
import styles from '../admin.module.css';

const PAGE_SIZE = 10;

export default function AdminInheritorsPage() {
  const [role, setRole] = useState<Role>('EDITOR');
  const [myId, setMyId] = useState<number | null>(null);
  const [keywordDraft, setKeywordDraft] = useState('');
  const [filters, setFilters] = useState<{
    keyword: string;
    status: ContentStatus | '';
    level: HeritageLevel | '';
  }>({ keyword: '', status: '', level: '' });
  const [page, setPage] = useState(1);
  const [data, setData] = useState<PageResult<AdminInheritorView>>({
    records: [],
    total: 0,
    page: 1,
    size: PAGE_SIZE,
  });
  const [loading, setLoading] = useState(true);
  const [busyId, setBusyId] = useState<number | null>(null);
  const [offlineTarget, setOfflineTarget] = useState<AdminInheritorView | null>(null);
  const [offlineReason, setOfflineReason] = useState('');
  const [offlineBusy, setOfflineBusy] = useState(false);

  useEffect(() => {
    queueMicrotask(() => {
      const user = getCurrentUser();
      if (user) {
        setRole(user.role);
        setMyId(user.id);
      }
    });
  }, []);

  const load = useCallback(async () => {
    setLoading(true);
    try {
      const res = await getAdminInheritors({
        keyword: filters.keyword || undefined,
        status: filters.status || undefined,
        level: filters.level || undefined,
        page,
        size: PAGE_SIZE,
      });
      setData(res);
    } catch (err) {
      toast.error(err instanceof Error ? err.message : '加载失败');
    } finally {
      setLoading(false);
    }
  }, [filters, page]);

  useEffect(() => {
    queueMicrotask(() => {
      void load();
    });
  }, [load]);

  const apply = (patch: Partial<typeof filters>) => {
    setFilters((prev) => ({ ...prev, ...patch }));
    setPage(1);
  };

  const isEditor = role === 'EDITOR';
  const canOffline = role === 'AUDITOR' || role === 'ADMIN';
  const canEditRow = (row: { creatorId: number; status: string }) =>
    isEditor &&
    myId !== null &&
    row.creatorId === myId &&
    (row.status === 'DRAFT' || row.status === 'REJECTED' || row.status === 'OFFLINE');
  const canSubmitRow = (row: { creatorId: number; status: string }) =>
    isEditor && myId !== null && row.creatorId === myId && row.status === 'DRAFT';
  const canDeleteRow = (row: { creatorId: number; status: string; publishedAt?: string | null }) =>
    isEditor &&
    myId !== null &&
    row.creatorId === myId &&
    (row.status === 'DRAFT' || row.status === 'REJECTED') &&
    !row.publishedAt;

  const handleSubmit = async (row: AdminInheritorView) => {
    if (!(await confirmDialog({ title: '提交审核', message: `确定提交「${row.name}」进入审核吗？提交后不可修改。`, confirmText: '提交审核' }))) return;
    setBusyId(row.id);
    try {
      await submitAdminContent('INHERITOR', row.id);
      toast.success('已提交审核');
      load();
    } catch (err) {
      toast.error(err instanceof Error ? err.message : '提交失败');
    } finally {
      setBusyId(null);
    }
  };

  const handleDelete = async (row: AdminInheritorView) => {
    if (!(await confirmDialog({ title: '删除传承人', message: `确定删除传承人「${row.name}」吗？此操作不可恢复。`, confirmText: '删除', danger: true }))) return;
    setBusyId(row.id);
    try {
      await deleteAdminContent('INHERITOR', row.id);
      toast.success('已删除');
      if (data.records.length === 1 && page > 1) setPage(page - 1);
      else load();
    } catch (err) {
      toast.error(err instanceof Error ? err.message : '删除失败');
    } finally {
      setBusyId(null);
    }
  };

  const confirmOffline = async () => {
    if (!offlineTarget) return;
    if (offlineReason.length > 200) {
      toast.error('下架原因最多 200 个字符');
      return;
    }
    setOfflineBusy(true);
    try {
      await offlineAdminContent('INHERITOR', offlineTarget.id, offlineReason.trim() || undefined);
      toast.success('已下架');
      setOfflineTarget(null);
      setOfflineReason('');
      load();
    } catch (err) {
      toast.error(err instanceof Error ? err.message : '下架失败');
    } finally {
      setOfflineBusy(false);
    }
  };

  return (
    <div>
      <div className={styles.head}>
        <div>
          <h1 className={styles.title}>传承人管理</h1>
          <div className={styles.subtitle}>
            {isEditor
              ? '管理你创建的传承人资料，并关联其代表性展品'
              : '查看全部传承人；已发布内容可执行下架操作'}
          </div>
        </div>
        <div className={styles.actions}>
          {isEditor && (
            <Link href="/admin/inheritors/create" className="btn btn-primary btn-sm">
              ＋ 新建传承人
            </Link>
          )}
        </div>
      </div>

      <div className={styles.filters}>
        <input
          className={`input ${styles.search}`}
          placeholder="搜索传承人姓名或关键词…"
          value={keywordDraft}
          onChange={(e) => setKeywordDraft(e.target.value)}
          onKeyDown={(e) => {
            if (e.key === 'Enter') apply({ keyword: keywordDraft.trim() });
          }}
        />
        <button
          className="btn btn-secondary btn-sm"
          onClick={() => apply({ keyword: keywordDraft.trim() })}
        >
          搜索
        </button>
        <select
          className="select"
          value={filters.status}
          onChange={(e) => apply({ status: e.target.value as ContentStatus | '' })}
        >
          <option value="">全部状态</option>
          {CONTENT_STATUS_OPTIONS.map((s) => (
            <option key={s} value={s}>
              {CONTENT_STATUS_LABELS[s]}
            </option>
          ))}
        </select>
        <select
          className="select"
          value={filters.level}
          onChange={(e) => apply({ level: e.target.value as HeritageLevel | '' })}
        >
          <option value="">全部级别</option>
          {HERITAGE_LEVEL_OPTIONS.map((lv) => (
            <option key={lv} value={lv}>
              {HERITAGE_LEVEL_LABELS[lv]}
            </option>
          ))}
        </select>
        {(filters.keyword || filters.status || filters.level) && (
          <button
            className="btn btn-ghost btn-sm"
            onClick={() => {
              setKeywordDraft('');
              setFilters({ keyword: '', status: '', level: '' });
              setPage(1);
            }}
          >
            重置
          </button>
        )}
        <span className={styles.spacer} />
        <span className="text-sm text-muted">共 {data.total} 条</span>
      </div>

      {loading ? (
        <div className="loading-block">
          <span className="spinner" />
          加载中…
        </div>
      ) : data.records.length === 0 ? (
        <div className="empty">
          <div className="empty-icon">◉</div>
          <div className="empty-title">暂无传承人</div>
          {isEditor && (
            <Link href="/admin/inheritors/create" className="btn btn-primary btn-sm mt-12">
              新建第一位传承人
            </Link>
          )}
        </div>
      ) : (
        <div className="table-wrap">
          <table className="data-table">
            <thead>
              <tr>
                <th>姓名</th>
                <th>级别</th>
                <th>地区</th>
                <th>出生年份</th>
                <th>状态</th>
                <th>创建者</th>
                <th>更新时间</th>
                <th>操作</th>
              </tr>
            </thead>
            <tbody>
              {data.records.map((row) => (
                <tr key={row.id}>
                  <td>
                    <Link
                      href={`/admin/inheritors/${row.id}`}
                      style={{ fontWeight: 600, color: 'var(--ink)' }}
                    >
                      {row.name}
                    </Link>
                    <div className="text-xs text-muted">ID #{row.id} · v{row.version}</div>
                  </td>
                  <td>
                    {row.levelLabel ? (
                      <span className={`badge ${levelBadgeClass(row.level)}`}>
                        {row.levelLabel}
                      </span>
                    ) : (
                      <span className="text-muted">—</span>
                    )}
                  </td>
                  <td>{row.region || '—'}</td>
                  <td>{row.birthYear || '—'}</td>
                  <td>
                    <StatusBadge status={row.status} label={row.statusLabel} />
                  </td>
                  <td>{row.creatorName}</td>
                  <td className="text-sm text-muted">{formatDateTime(row.updatedAt)}</td>
                  <td>
                    <div className="table-actions">
                      <Link
                        href={`/admin/inheritors/${row.id}`}
                        className="btn btn-outline btn-sm"
                      >
                        {canEditRow(row) ? '编辑' : '查看'}
                      </Link>
                      {canSubmitRow(row) && (
                        <button
                          className="btn btn-primary btn-sm"
                          disabled={busyId === row.id}
                          onClick={() => handleSubmit(row)}
                        >
                          提交审核
                        </button>
                      )}
                      {canDeleteRow(row) && (
                        <button
                          className="btn btn-danger-outline btn-sm"
                          disabled={busyId === row.id}
                          onClick={() => handleDelete(row)}
                        >
                          删除
                        </button>
                      )}
                      {canOffline && row.status === 'PUBLISHED' && (
                        <button
                          className="btn btn-danger-outline btn-sm"
                          onClick={() => {
                            setOfflineTarget(row);
                            setOfflineReason('');
                          }}
                        >
                          下架
                        </button>
                      )}
                    </div>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}

      <Pagination page={page} size={PAGE_SIZE} total={data.total} onChange={setPage} />

      <Modal
        open={!!offlineTarget}
        onClose={() => !offlineBusy && setOfflineTarget(null)}
        title="下架传承人"
        footer={
          <>
            <button
              className="btn btn-outline"
              onClick={() => setOfflineTarget(null)}
              disabled={offlineBusy}
            >
              取消
            </button>
            <button className="btn btn-danger" onClick={confirmOffline} disabled={offlineBusy}>
              {offlineBusy ? '处理中…' : '确认下架'}
            </button>
          </>
        }
      >
        <p className="mb-12">
          确定下架「<strong>{offlineTarget?.name}</strong>」吗？下架后前台将不再展示，编辑修改后可重新提交审核。
        </p>
        <div className="field">
          <label className="field-label">下架原因（可选，最多 200 字）</label>
          <textarea
            className="textarea"
            maxLength={200}
            placeholder="请填写下架原因…"
            value={offlineReason}
            onChange={(e) => setOfflineReason(e.target.value)}
          />
        </div>
      </Modal>
    </div>
  );
}
