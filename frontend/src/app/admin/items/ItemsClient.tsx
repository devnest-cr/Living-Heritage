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
  AdminItemView,
  CategoryView,
  ContentStatus,
  PageResult,
  Role,
} from '@/lib/types';
import {
  CONTENT_STATUS_LABELS,
  CONTENT_STATUS_OPTIONS,
  formatDateTime,
  levelBadgeClass,
} from '@/lib/utils';
import {
  deleteAdminContent,
  getAdminItems,
  offlineAdminContent,
  submitAdminContent,
} from '@/services/admin';
import { getCategories } from '@/services/content';
import styles from '../admin.module.css';

const PAGE_SIZE = 10;

export default function AdminItemsPage() {
  const [role, setRole] = useState<Role>('EDITOR');
  const [myId, setMyId] = useState<number | null>(null);
  const [categories, setCategories] = useState<CategoryView[]>([]);
  const [keywordDraft, setKeywordDraft] = useState('');
  const [filters, setFilters] = useState<{
    keyword: string;
    status: ContentStatus | '';
    category: string;
  }>({ keyword: '', status: '', category: '' });
  const [page, setPage] = useState(1);
  const [data, setData] = useState<PageResult<AdminItemView>>({
    records: [],
    total: 0,
    page: 1,
    size: PAGE_SIZE,
  });
  const [loading, setLoading] = useState(true);
  const [busyId, setBusyId] = useState<number | null>(null);
  const [offlineTarget, setOfflineTarget] = useState<AdminItemView | null>(null);
  const [offlineReason, setOfflineReason] = useState('');
  const [offlineBusy, setOfflineBusy] = useState(false);

  useEffect(() => {
    queueMicrotask(() => {
      const user = getCurrentUser();
      if (user) {
        setRole(user.role);
        setMyId(user.id);
      }
      getCategories().then(setCategories).catch(() => undefined);
    });
  }, []);

  const load = useCallback(async () => {
    setLoading(true);
    try {
      const res = await getAdminItems({
        keyword: filters.keyword || undefined,
        status: filters.status || undefined,
        category: filters.category || undefined,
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

  const handleSubmit = async (row: AdminItemView) => {
    if (!(await confirmDialog({ title: '提交审核', message: `确定提交「${row.name}」进入审核吗？提交后不可修改。`, confirmText: '提交审核' }))) return;
    setBusyId(row.id);
    try {
      await submitAdminContent('ITEM', row.id);
      toast.success('已提交审核');
      load();
    } catch (err) {
      toast.error(err instanceof Error ? err.message : '提交失败');
    } finally {
      setBusyId(null);
    }
  };

  const handleDelete = async (row: AdminItemView) => {
    if (!(await confirmDialog({ title: '删除展品', message: `确定删除展品「${row.name}」吗？此操作不可恢复。`, confirmText: '删除', danger: true }))) return;
    setBusyId(row.id);
    try {
      await deleteAdminContent('ITEM', row.id);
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
      await offlineAdminContent('ITEM', offlineTarget.id, offlineReason.trim() || undefined);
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
          <h1 className={styles.title}>展品管理</h1>
          <div className={styles.subtitle}>
            {isEditor
              ? '管理你创建的展品：编辑、提交审核、删除草稿或已驳回内容'
              : '查看全部展品；已发布内容可执行下架操作'}
          </div>
        </div>
        <div className={styles.actions}>
          {isEditor && (
            <Link href="/admin/items/create" className="btn btn-primary btn-sm">
              ＋ 新建展品
            </Link>
          )}
        </div>
      </div>

      <div className={styles.filters}>
        <input
          className={`input ${styles.search}`}
          placeholder="搜索展品名称或关键词…"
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
          value={filters.category}
          onChange={(e) => apply({ category: e.target.value })}
        >
          <option value="">全部分类</option>
          {categories.map((c) => (
            <option key={c.id} value={c.id}>
              {c.name}
            </option>
          ))}
        </select>
        {(filters.keyword || filters.status || filters.category) && (
          <button
            className="btn btn-ghost btn-sm"
            onClick={() => {
              setKeywordDraft('');
              setFilters({ keyword: '', status: '', category: '' });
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
          <div className="empty-icon">◈</div>
          <div className="empty-title">暂无展品</div>
          {isEditor && (
            <Link href="/admin/items/create" className="btn btn-primary btn-sm mt-12">
              新建第一件展品
            </Link>
          )}
        </div>
      ) : (
        <div className="table-wrap">
          <table className="data-table">
            <thead>
              <tr>
                <th>展品名称</th>
                <th>分类 / 级别</th>
                <th>地区</th>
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
                      href={`/admin/items/${row.id}`}
                      style={{ fontWeight: 600, color: 'var(--ink)' }}
                    >
                      {row.name}
                    </Link>
                    <div className="text-xs text-muted">ID #{row.id} · v{row.version}</div>
                  </td>
                  <td>
                    <div className="flex flex-wrap" style={{ gap: 6 }}>
                      {row.categoryName && <span>{row.categoryName}</span>}
                      {row.levelLabel && (
                        <span className={`badge ${levelBadgeClass(row.level)}`}>
                          {row.levelLabel}
                        </span>
                      )}
                      {!row.categoryName && !row.levelLabel && <span className="text-muted">—</span>}
                    </div>
                  </td>
                  <td>{row.region || '—'}</td>
                  <td>
                    <StatusBadge status={row.status} label={row.statusLabel} />
                  </td>
                  <td>{row.creatorName}</td>
                  <td className="text-sm text-muted">{formatDateTime(row.updatedAt)}</td>
                  <td>
                    <div className="table-actions">
                      <Link href={`/admin/items/${row.id}`} className="btn btn-outline btn-sm">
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
        title="下架展品"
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
            placeholder="例如：内容需要更新、图文有误等"
            value={offlineReason}
            onChange={(e) => setOfflineReason(e.target.value)}
          />
        </div>
      </Modal>
    </div>
  );
}
