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
  AdminExhibitionView,
  ContentStatus,
  PageResult,
  Role,
} from '@/lib/types';
import {
  CONTENT_STATUS_LABELS,
  CONTENT_STATUS_OPTIONS,
  exhibitionPhase,
  formatDateISO,
  formatDateTime,
} from '@/lib/utils';
import {
  deleteAdminContent,
  getAdminExhibitions,
  offlineAdminContent,
  submitAdminContent,
} from '@/services/admin';
import styles from '../admin.module.css';

const PAGE_SIZE = 10;

export default function AdminExhibitionsPage() {
  const [role, setRole] = useState<Role>('EDITOR');
  const [myId, setMyId] = useState<number | null>(null);
  const [keywordDraft, setKeywordDraft] = useState('');
  const [filters, setFilters] = useState<{ keyword: string; status: ContentStatus | '' }>({
    keyword: '',
    status: '',
  });
  const [page, setPage] = useState(1);
  const [data, setData] = useState<PageResult<AdminExhibitionView>>({
    records: [],
    total: 0,
    page: 1,
    size: PAGE_SIZE,
  });
  const [loading, setLoading] = useState(true);
  const [busyId, setBusyId] = useState<number | null>(null);
  const [offlineTarget, setOfflineTarget] = useState<AdminExhibitionView | null>(null);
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
      const res = await getAdminExhibitions({
        keyword: filters.keyword || undefined,
        status: filters.status || undefined,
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

  const handleSubmit = async (row: AdminExhibitionView) => {
    if (!(await confirmDialog({ title: '提交审核', message: `确定提交「${row.name}」进入审核吗？提交后不可修改。`, confirmText: '提交审核' }))) return;
    setBusyId(row.id);
    try {
      await submitAdminContent('EXHIBITION', row.id);
      toast.success('已提交审核');
      load();
    } catch (err) {
      toast.error(err instanceof Error ? err.message : '提交失败');
    } finally {
      setBusyId(null);
    }
  };

  const handleDelete = async (row: AdminExhibitionView) => {
    if (!(await confirmDialog({ title: '删除展览', message: `确定删除展览「${row.name}」吗？此操作不可恢复。`, confirmText: '删除', danger: true }))) return;
    setBusyId(row.id);
    try {
      await deleteAdminContent('EXHIBITION', row.id);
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
      await offlineAdminContent('EXHIBITION', offlineTarget.id, offlineReason.trim() || undefined);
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
          <h1 className={styles.title}>展览管理</h1>
          <div className={styles.subtitle}>
            {isEditor
              ? '管理你创建的专题展览，编排展品顺序与解说'
              : '查看全部展览；已发布内容可执行下架操作'}
          </div>
        </div>
        <div className={styles.actions}>
          {isEditor && (
            <Link href="/admin/exhibitions/create" className="btn btn-primary btn-sm">
              ＋ 新建展览
            </Link>
          )}
        </div>
      </div>

      <div className={styles.filters}>
        <input
          className={`input ${styles.search}`}
          placeholder="搜索展览名称或关键词…"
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
        {(filters.keyword || filters.status) && (
          <button
            className="btn btn-ghost btn-sm"
            onClick={() => {
              setKeywordDraft('');
              setFilters({ keyword: '', status: '' });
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
          <div className="empty-icon">▤</div>
          <div className="empty-title">暂无展览</div>
          {isEditor && (
            <Link href="/admin/exhibitions/create" className="btn btn-primary btn-sm mt-12">
              新建第一个展览
            </Link>
          )}
        </div>
      ) : (
        <div className="table-wrap">
          <table className="data-table">
            <thead>
              <tr>
                <th>展览名称</th>
                <th>展期</th>
                <th>当前阶段</th>
                <th>状态</th>
                <th>创建者</th>
                <th>更新时间</th>
                <th>操作</th>
              </tr>
            </thead>
            <tbody>
              {data.records.map((row) => {
                const phase = exhibitionPhase(row.startDate, row.endDate);
                return (
                  <tr key={row.id}>
                    <td>
                      <Link
                        href={`/admin/exhibitions/${row.id}`}
                        style={{ fontWeight: 600, color: 'var(--ink)' }}
                      >
                        {row.name}
                      </Link>
                      <div className="text-xs text-muted">
                        {row.subtitle || `ID #${row.id} · v${row.version}`}
                      </div>
                    </td>
                    <td className="text-sm">
                      {row.startDate || row.endDate
                        ? `${row.startDate ? formatDateISO(row.startDate) : '即日起'} ~ ${
                            row.endDate ? formatDateISO(row.endDate) : '长期'
                          }`
                        : '未设置'}
                    </td>
                    <td>
                      <span className={`badge ${phase.className}`}>{phase.label}</span>
                    </td>
                    <td>
                      <StatusBadge status={row.status} label={row.statusLabel} />
                    </td>
                    <td>{row.creatorName}</td>
                    <td className="text-sm text-muted">{formatDateTime(row.updatedAt)}</td>
                    <td>
                      <div className="table-actions">
                        <Link
                          href={`/admin/exhibitions/${row.id}`}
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
                );
              })}
            </tbody>
          </table>
        </div>
      )}

      <Pagination page={page} size={PAGE_SIZE} total={data.total} onChange={setPage} />

      <Modal
        open={!!offlineTarget}
        onClose={() => !offlineBusy && setOfflineTarget(null)}
        title="下架展览"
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
