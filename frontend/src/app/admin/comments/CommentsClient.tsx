'use client';

import Link from 'next/link';
import { useCallback, useEffect, useState } from 'react';
import { confirmDialog } from '@/components/Confirm';
import Modal from '@/components/Modal';
import Pagination from '@/components/Pagination';
import { toast } from '@/components/Toast';
import {
  AdminCommentView,
  CommentStatus,
  ContentType,
  PageResult,
} from '@/lib/types';
import {
  COMMENT_STATUS_LABELS,
  CONTENT_TYPE_LABELS,
  CONTENT_TYPE_OPTIONS,
  formatDateTime,
} from '@/lib/utils';
import {
  deleteAdminComment,
  getAdminComments,
  hideComment,
  showComment,
} from '@/services/admin';
import styles from '../admin.module.css';

const PAGE_SIZE = 20;

export default function AdminCommentsPage() {
  const [type, setType] = useState<ContentType | ''>('');
  const [status, setStatus] = useState<CommentStatus | ''>('');
  const [keywordDraft, setKeywordDraft] = useState('');
  const [keyword, setKeyword] = useState('');
  const [page, setPage] = useState(1);
  const [data, setData] = useState<PageResult<AdminCommentView>>({
    records: [],
    total: 0,
    page: 1,
    size: PAGE_SIZE,
  });
  const [loading, setLoading] = useState(true);
  const [busyId, setBusyId] = useState<number | null>(null);

  const [hideTarget, setHideTarget] = useState<AdminCommentView | null>(null);
  const [hideReason, setHideReason] = useState('');
  const [hideBusy, setHideBusy] = useState(false);

  const load = useCallback(async () => {
    setLoading(true);
    try {
      const res = await getAdminComments({
        type: type || undefined,
        status: status || undefined,
        keyword: keyword || undefined,
        page,
        size: PAGE_SIZE,
      });
      setData(res);
    } catch (err) {
      toast.error(err instanceof Error ? err.message : '加载失败');
    } finally {
      setLoading(false);
    }
  }, [type, status, keyword, page]);

  useEffect(() => {
    queueMicrotask(() => {
      void load();
    });
  }, [load]);

  const handleShow = async (c: AdminCommentView) => {
    setBusyId(c.id);
    try {
      await showComment(c.id);
      toast.success('评论已恢复显示');
      load();
    } catch (err) {
      toast.error(err instanceof Error ? err.message : '操作失败');
    } finally {
      setBusyId(null);
    }
  };

  const handleDelete = async (c: AdminCommentView) => {
    if (!(await confirmDialog({ title: '删除评论', message: '确定删除这条评论吗？此操作不可恢复。', confirmText: '删除', danger: true }))) return;
    setBusyId(c.id);
    try {
      await deleteAdminComment(c.id);
      toast.success('评论已删除');
      if (data.records.length === 1 && page > 1) setPage(page - 1);
      else load();
    } catch (err) {
      toast.error(err instanceof Error ? err.message : '删除失败');
    } finally {
      setBusyId(null);
    }
  };

  const confirmHide = async () => {
    if (!hideTarget) return;
    if (hideReason.length > 200) {
      toast.error('隐藏原因最多 200 个字符');
      return;
    }
    setHideBusy(true);
    try {
      await hideComment(hideTarget.id, hideReason.trim() || undefined);
      toast.success('评论已隐藏');
      setHideTarget(null);
      setHideReason('');
      load();
    } catch (err) {
      toast.error(err instanceof Error ? err.message : '隐藏失败');
    } finally {
      setHideBusy(false);
    }
  };

  const targetUrl = (c: AdminCommentView) => {
    if (c.type === 'ITEM') return `/items/${c.targetId}`;
    if (c.type === 'INHERITOR') return `/inheritors/${c.targetId}`;
    return `/exhibitions/${c.targetId}`;
  };

  const hasFilter = type || status || keyword;

  return (
    <div>
      <div className={styles.head}>
        <div>
          <h1 className={styles.title}>评论管理</h1>
          <div className={styles.subtitle}>
            查看全部用户评论，可隐藏违规评论（填写原因）或恢复显示；隐藏原因会展示给评论作者
          </div>
        </div>
      </div>

      <div className={styles.filters}>
        <select
          className="select"
          value={type}
          onChange={(e) => {
            setType(e.target.value as ContentType | '');
            setPage(1);
          }}
        >
          <option value="">全部内容类型</option>
          {CONTENT_TYPE_OPTIONS.map((t) => (
            <option key={t} value={t}>
              {CONTENT_TYPE_LABELS[t]}
            </option>
          ))}
        </select>
        <select
          className="select"
          value={status}
          onChange={(e) => {
            setStatus(e.target.value as CommentStatus | '');
            setPage(1);
          }}
        >
          <option value="">全部状态</option>
          <option value="VISIBLE">{COMMENT_STATUS_LABELS.VISIBLE}</option>
          <option value="HIDDEN">{COMMENT_STATUS_LABELS.HIDDEN}</option>
        </select>
        <input
          className={`input ${styles.search}`}
          placeholder="搜索评论内容或用户…"
          value={keywordDraft}
          onChange={(e) => setKeywordDraft(e.target.value)}
          onKeyDown={(e) => {
            if (e.key === 'Enter') {
              setKeyword(keywordDraft.trim());
              setPage(1);
            }
          }}
        />
        <button
          className="btn btn-secondary btn-sm"
          onClick={() => {
            setKeyword(keywordDraft.trim());
            setPage(1);
          }}
        >
          搜索
        </button>
        {hasFilter && (
          <button
            className="btn btn-ghost btn-sm"
            onClick={() => {
              setType('');
              setStatus('');
              setKeywordDraft('');
              setKeyword('');
              setPage(1);
            }}
          >
            重置
          </button>
        )}
        <span className={styles.spacer} />
        <span className="text-sm text-muted">共 {data.total} 条评论</span>
      </div>

      {loading ? (
        <div className="loading-block">
          <span className="spinner" />
          评论加载中…
        </div>
      ) : data.records.length === 0 ? (
        <div className="empty">
          <div className="empty-icon">✎</div>
          <div className="empty-title">暂无符合条件的评论</div>
        </div>
      ) : (
        <div className="table-wrap">
          <table className="data-table" style={{ minWidth: 900 }}>
            <thead>
              <tr>
                <th>评论内容</th>
                <th>所属内容</th>
                <th>评论用户</th>
                <th>状态</th>
                <th>发表时间</th>
                <th>操作</th>
              </tr>
            </thead>
            <tbody>
              {data.records.map((c) => (
                <tr key={c.id}>
                  <td style={{ maxWidth: 320 }}>
                    <div className="pre-wrap" style={{ fontSize: 13.5 }}>
                      {c.content}
                    </div>
                    {c.status === 'HIDDEN' && (
                      <div className="text-xs text-muted" style={{ marginTop: 4 }}>
                        隐藏原因：{c.hiddenReason || '—'}
                        {c.hiddenByName ? ` · 操作人 ${c.hiddenByName}` : ''}
                        {c.hiddenAt ? ` · ${formatDateTime(c.hiddenAt)}` : ''}
                      </div>
                    )}
                  </td>
                  <td>
                    <span className="badge badge-gold">{c.typeLabel}</span>
                    <Link
                      href={targetUrl(c)}
                      target="_blank"
                      style={{ display: 'block', marginTop: 4, fontWeight: 500 }}
                    >
                      {c.targetName}
                    </Link>
                    <div className="text-xs text-muted">#{c.targetId}</div>
                  </td>
                  <td>
                    <div style={{ fontWeight: 500 }}>{c.nickname || '—'}</div>
                    <div className="text-xs text-muted">@{c.username}</div>
                  </td>
                  <td>
                    <span className={`badge badge-${c.status.toLowerCase()}`}>
                      {c.statusLabel}
                    </span>
                  </td>
                  <td className="text-sm text-muted">{formatDateTime(c.createdAt)}</td>
                  <td>
                    <div className="table-actions">
                      {c.status === 'VISIBLE' ? (
                        <button
                          className="btn btn-danger-outline btn-sm"
                          disabled={busyId === c.id}
                          onClick={() => {
                            setHideTarget(c);
                            setHideReason('');
                          }}
                        >
                          隐藏
                        </button>
                      ) : (
                        <button
                          className="btn btn-primary btn-sm"
                          disabled={busyId === c.id}
                          onClick={() => handleShow(c)}
                        >
                          恢复显示
                        </button>
                      )}
                      <button
                        className="btn btn-danger-outline btn-sm"
                        disabled={busyId === c.id}
                        onClick={() => handleDelete(c)}
                      >
                        删除
                      </button>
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
        open={!!hideTarget}
        onClose={() => !hideBusy && setHideTarget(null)}
        title="隐藏评论"
        footer={
          <>
            <button
              className="btn btn-outline"
              onClick={() => setHideTarget(null)}
              disabled={hideBusy}
            >
              取消
            </button>
            <button className="btn btn-danger" onClick={confirmHide} disabled={hideBusy}>
              {hideBusy ? '处理中…' : '确认隐藏'}
            </button>
          </>
        }
      >
        <div className="alert alert-warn mb-12">
          评论内容：{hideTarget?.content}
        </div>
        <div className="field">
          <label className="field-label">隐藏原因（可选，最多 200 字，将展示给作者）</label>
          <textarea
            className="textarea"
            maxLength={200}
            placeholder="例如：含有不当言论、广告信息等"
            value={hideReason}
            onChange={(e) => setHideReason(e.target.value)}
          />
        </div>
      </Modal>
    </div>
  );
}
