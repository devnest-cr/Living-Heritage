'use client';

import Link from 'next/link';
import { useCallback, useEffect, useState } from 'react';
import { confirmDialog } from '@/components/Confirm';
import Modal from '@/components/Modal';
import Pagination from '@/components/Pagination';
import StatusBadge from '@/components/StatusBadge';
import { toast } from '@/components/Toast';
import {
  AuditDetailView,
  AuditLogView,
  AuditTaskView,
  ContentType,
  PageResult,
} from '@/lib/types';
import {
  AUDIT_ACTION_LABELS,
  AUDIT_ACTION_OPTIONS,
  CONTENT_TYPE_LABELS,
  CONTENT_TYPE_OPTIONS,
  formatDateTime,
  formatRelative,
} from '@/lib/utils';
import {
  approveAudit,
  getAuditDetail,
  getAuditLogs,
  getPendingAudits,
  rejectAudit,
} from '@/services/admin';
import styles from '../admin.module.css';
import local from './audits.module.css';

const PAGE_SIZE = 10;
const LOG_PAGE_SIZE = 20;

const ACTION_BADGE: Record<string, string> = {
  SUBMIT: 'badge-pending',
  APPROVE: 'badge-published',
  REJECT: 'badge-rejected',
  OFFLINE: 'badge-offline',
};

// 富文本字段识别（审核对比里 content 等字段存的是 HTML）
const HTML_RE =
  /<\/?(p|div|br|img|h[1-6]|ul|ol|li|strong|em|b|i|u|blockquote|table|thead|tbody|tr|td|th|video|audio|source|figure|figcaption|span|a)\b[^>]*>/i;
const IMAGE_URL_RE = /^(\/|https?:\/\/).+\.(png|jpe?g|gif|webp|bmp|svg)(\?.*)?$/i;

/** 审核字段单元格：富文本渲染预览 + 可切源码，图片地址直接显示缩略图 */
function FieldValue({ value }: { value: string | null | undefined }) {
  const [raw, setRaw] = useState(false);

  if (value === null || value === undefined || value === '') {
    return <span className="text-muted">（无）</span>;
  }
  const text = String(value);
  const trimmed = text.trim();

  if (!HTML_RE.test(text) && IMAGE_URL_RE.test(trimmed)) {
    return (
      <a href={trimmed} target="_blank" rel="noreferrer" className={local.imageWrap} title="点击查看原图">
        {/* eslint-disable-next-line @next/next/no-img-element */}
        <img src={trimmed} alt="审核预览" className={local.imageThumb} />
        <span className={local.imageCaption}>{trimmed}</span>
      </a>
    );
  }

  if (!HTML_RE.test(text)) {
    return <div className={local.plainText}>{text}</div>;
  }

  return (
    <div className={local.richCell}>
      <div className={local.richBar}>
        <span className="text-xs text-muted">富文本 · 预览</span>
        <button type="button" className={local.richToggle} onClick={() => setRaw((v) => !v)}>
          {raw ? '看预览' : '看源码'}
        </button>
      </div>
      {raw ? (
        <div className={local.richSource}>{text}</div>
      ) : (
        <div
          className={`prose ${local.richPreview}`}
          dangerouslySetInnerHTML={{ __html: text }}
        />
      )}
    </div>
  );
}

export default function AdminAuditsPage() {
  const [tab, setTab] = useState<'pending' | 'logs'>('pending');

  // 待审核
  const [type, setType] = useState<ContentType>('ITEM');
  const [keywordDraft, setKeywordDraft] = useState('');
  const [keyword, setKeyword] = useState('');
  const [page, setPage] = useState(1);
  const [data, setData] = useState<PageResult<AuditTaskView>>({
    records: [],
    total: 0,
    page: 1,
    size: PAGE_SIZE,
  });
  const [loading, setLoading] = useState(true);

  // 审核详情
  const [detailOpen, setDetailOpen] = useState(false);
  const [detail, setDetail] = useState<AuditDetailView | null>(null);
  const [detailLoading, setDetailLoading] = useState(false);
  const [reason, setReason] = useState('');
  const [deciding, setDeciding] = useState<'approve' | 'reject' | null>(null);

  // 审核日志
  const [logType, setLogType] = useState<ContentType | ''>('');
  const [logAction, setLogAction] = useState('');
  const [logContentId, setLogContentId] = useState('');
  const [logPage, setLogPage] = useState(1);
  const [logs, setLogs] = useState<PageResult<AuditLogView>>({
    records: [],
    total: 0,
    page: 1,
    size: LOG_PAGE_SIZE,
  });
  const [logsLoading, setLogsLoading] = useState(false);

  const loadPending = useCallback(async () => {
    setLoading(true);
    try {
      const res = await getPendingAudits({
        type,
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
  }, [type, keyword, page]);

  useEffect(() => {
    queueMicrotask(() => {
      if (tab === 'pending') void loadPending();
    });
  }, [tab, loadPending]);

  const loadLogs = useCallback(async () => {
    setLogsLoading(true);
    try {
      const res = await getAuditLogs({
        type: logType || undefined,
        action: logAction || undefined,
        contentId: logContentId.trim() ? Number(logContentId) : undefined,
        page: logPage,
        size: LOG_PAGE_SIZE,
      });
      setLogs(res);
    } catch (err) {
      toast.error(err instanceof Error ? err.message : '日志加载失败');
    } finally {
      setLogsLoading(false);
    }
  }, [logType, logAction, logContentId, logPage]);

  useEffect(() => {
    queueMicrotask(() => {
      if (tab === 'logs') void loadLogs();
    });
  }, [tab, loadLogs]);

  const openDetail = async (task: AuditTaskView) => {
    setDetailOpen(true);
    setDetail(null);
    setReason('');
    setDetailLoading(true);
    try {
      const res = await getAuditDetail(task.type, task.contentId);
      setDetail(res);
    } catch (err) {
      toast.error(err instanceof Error ? err.message : '审核详情加载失败');
      setDetailOpen(false);
    } finally {
      setDetailLoading(false);
    }
  };

  const decide = async (action: 'approve' | 'reject') => {
    if (!detail || deciding) return;
    if (action === 'reject' && !reason.trim()) {
      toast.error('驳回时必须填写驳回原因');
      return;
    }
    if (reason.length > 200) {
      toast.error('原因最多 200 个字符');
      return;
    }
    if (action === 'reject' && !(await confirmDialog({ title: '驳回内容', message: '确定驳回该内容吗？驳回后编辑可修改并重新提交。', confirmText: '确认驳回', danger: true }))) return;
    setDeciding(action);
    try {
      const res =
        action === 'approve'
          ? await approveAudit(detail.type, detail.contentId, {
              version: detail.version,
              reason: reason.trim() || undefined,
            })
          : await rejectAudit(detail.type, detail.contentId, {
              version: detail.version,
              reason: reason.trim(),
            });
      setDetail(res);
      toast.success(action === 'approve' ? '审核通过，内容已发布' : '已驳回');
      setReason('');
      loadPending();
    } catch (err) {
      toast.error(err instanceof Error ? err.message : '审核操作失败');
      // 版本冲突等情况：重新拉取最新详情
      try {
        const fresh = await getAuditDetail(detail.type, detail.contentId);
        setDetail(fresh);
      } catch {
        /* ignore */
      }
      loadPending();
    } finally {
      setDeciding(null);
    }
  };

  return (
    <div>
      <div className={styles.head}>
        <div>
          <h1 className={styles.title}>审核台</h1>
          <div className={styles.subtitle}>
            审核内容编辑提交的展品、传承人与展览；通过后前台可见，驳回需填写原因
          </div>
        </div>
      </div>

      <div className="tabs">
        <button
          className={`tab ${tab === 'pending' ? 'tab-active' : ''}`}
          onClick={() => setTab('pending')}
        >
          待审核内容
        </button>
        <button
          className={`tab ${tab === 'logs' ? 'tab-active' : ''}`}
          onClick={() => setTab('logs')}
        >
          审核日志
        </button>
      </div>

      {tab === 'pending' ? (
        <>
          <div className={styles.filters}>
            <div className="pill-group">
              {CONTENT_TYPE_OPTIONS.map((t) => (
                <button
                  key={t}
                  className={`pill ${type === t ? 'pill-active' : ''}`}
                  onClick={() => {
                    setType(t);
                    setPage(1);
                  }}
                >
                  {CONTENT_TYPE_LABELS[t]}
                </button>
              ))}
            </div>
            <input
              className={`input ${styles.search}`}
              placeholder="搜索待审核内容名称…"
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
            {keyword && (
              <button
                className="btn btn-ghost btn-sm"
                onClick={() => {
                  setKeywordDraft('');
                  setKeyword('');
                  setPage(1);
                }}
              >
                重置
              </button>
            )}
            <span className={styles.spacer} />
            <span className="text-sm text-muted">共 {data.total} 条待审核</span>
          </div>

          {loading ? (
            <div className="loading-block">
              <span className="spinner" />
              待审核列表加载中…
            </div>
          ) : data.records.length === 0 ? (
            <div className="empty">
              <div className="empty-icon">✓</div>
              <div className="empty-title">暂无待审核的{CONTENT_TYPE_LABELS[type]}</div>
              <p className="text-sm">所有提交都已处理完毕</p>
            </div>
          ) : (
            <div className="table-wrap">
              <table className="data-table">
                <thead>
                  <tr>
                    <th>内容名称</th>
                    <th>类型</th>
                    <th>提交人</th>
                    <th>提交时间</th>
                    <th>版本</th>
                    <th>操作</th>
                  </tr>
                </thead>
                <tbody>
                  {data.records.map((task) => (
                    <tr key={`${task.type}-${task.contentId}`}>
                      <td>
                        <span style={{ fontWeight: 600 }}>{task.name}</span>
                        {task.republish && (
                          <span className="badge badge-gold" style={{ marginLeft: 6 }}>
                            重新提交
                          </span>
                        )}
                        <div className="text-xs text-muted">
                          ID #{task.contentId}
                        </div>
                      </td>
                      <td>{task.typeLabel}</td>
                      <td>{task.creatorName}</td>
                      <td>
                        <div className="text-sm">{formatDateTime(task.submittedAt)}</div>
                        <div className="text-xs text-muted">
                          提交于 {formatRelative(task.submittedAt)}
                        </div>
                      </td>
                      <td>v{task.version}</td>
                      <td>
                        <button
                          className="btn btn-primary btn-sm"
                          onClick={() => openDetail(task)}
                        >
                          审核
                        </button>
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )}

          <Pagination page={page} size={PAGE_SIZE} total={data.total} onChange={setPage} />
        </>
      ) : (
        <>
          <div className={styles.filters}>
            <select
              className="select"
              value={logType}
              onChange={(e) => {
                setLogType(e.target.value as ContentType | '');
                setLogPage(1);
              }}
            >
              <option value="">全部类型</option>
              {CONTENT_TYPE_OPTIONS.map((t) => (
                <option key={t} value={t}>
                  {CONTENT_TYPE_LABELS[t]}
                </option>
              ))}
            </select>
            <select
              className="select"
              value={logAction}
              onChange={(e) => {
                setLogAction(e.target.value);
                setLogPage(1);
              }}
            >
              <option value="">全部操作</option>
              {AUDIT_ACTION_OPTIONS.map((a) => (
                <option key={a} value={a}>
                  {AUDIT_ACTION_LABELS[a]}
                </option>
              ))}
            </select>
            <input
              className="input"
              style={{ width: 130 }}
              placeholder="内容 ID"
              inputMode="numeric"
              value={logContentId}
              onChange={(e) => {
                setLogContentId(e.target.value.replace(/\D/g, ''));
                setLogPage(1);
              }}
            />
            {(logType || logAction || logContentId) && (
              <button
                className="btn btn-ghost btn-sm"
                onClick={() => {
                  setLogType('');
                  setLogAction('');
                  setLogContentId('');
                  setLogPage(1);
                }}
              >
                重置
              </button>
            )}
            <span className={styles.spacer} />
            <span className="text-sm text-muted">共 {logs.total} 条日志</span>
          </div>

          {logsLoading ? (
            <div className="loading-block">
              <span className="spinner" />
              审核日志加载中…
            </div>
          ) : logs.records.length === 0 ? (
            <div className="empty">暂无审核日志</div>
          ) : (
            <div className="table-wrap">
              <table className="data-table">
                <thead>
                  <tr>
                    <th>时间</th>
                    <th>内容</th>
                    <th>操作</th>
                    <th>状态变化</th>
                    <th>原因 / 备注</th>
                    <th>操作人</th>
                  </tr>
                </thead>
                <tbody>
                  {logs.records.map((log) => (
                    <tr key={log.id}>
                      <td className="text-sm text-muted">{formatDateTime(log.createdAt)}</td>
                      <td>
                        <span style={{ fontWeight: 500 }}>{log.contentName}</span>
                        <div className="text-xs text-muted">
                          {log.typeLabel} · #{log.contentId} · v{log.contentVersion}
                        </div>
                      </td>
                      <td>
                        <span className={`badge ${ACTION_BADGE[log.action] || 'badge-gray'}`}>
                          {log.actionLabel}
                        </span>
                      </td>
                      <td className="text-sm">
                        {log.fromStatusLabel} → {log.toStatusLabel}
                      </td>
                      <td className="cell-ellipsis" title={log.reason || ''}>
                        {log.reason || '—'}
                      </td>
                      <td>{log.operatorName}</td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )}

          <Pagination
            page={logPage}
            size={LOG_PAGE_SIZE}
            total={logs.total}
            onChange={setLogPage}
          />
        </>
      )}

      {/* 审核详情弹窗 */}
      <Modal
        open={detailOpen}
        onClose={() => !deciding && setDetailOpen(false)}
        title={detail ? `审核详情 · ${detail.name}` : '审核详情'}
        width={900}
      >
        {detailLoading || !detail ? (
          <div className="loading-block">
            <span className="spinner" />
            审核详情加载中…
          </div>
        ) : (
          <div>
            <div className={local.detailHead}>
              <div>
                <div className="flex flex-wrap" style={{ gap: 8 }}>
                  <span className="badge badge-gold">{detail.typeLabel}</span>
                  <StatusBadge status={detail.status} label={detail.statusLabel} />
                  <span className="text-xs text-muted">内容 ID #{detail.contentId} · v{detail.version}</span>
                </div>
                <h3 className={local.detailName}>{detail.name}</h3>
                <div className={local.detailMeta}>
                  <span>提交人：{detail.creatorName}</span>
                  <span>更新于：{formatDateTime(detail.updatedAt)}</span>
                  {detail.publishedAt && <span>首次发布：{formatDateTime(detail.publishedAt)}</span>}
                </div>
              </div>
              <div className={local.snapshotInfo}>
                {detail.lastSnapshotNo === null ? (
                  <span className="badge badge-gray">首次审核 · 暂无历史版本</span>
                ) : (
                  <span className="badge badge-gold">
                    对比基准：第 {detail.lastSnapshotNo} 次通过版本（
                    {detail.lastSnapshotAt ? formatDateTime(detail.lastSnapshotAt) : '—'}）
                  </span>
                )}
              </div>
            </div>

            <h4 className={local.sectionTitle}>与上次审核通过版本逐字段对比</h4>
            {detail.fields.length === 0 ? (
              <div className="text-sm text-muted">暂无可对比的字段</div>
            ) : (
              <div className="table-wrap" style={{ boxShadow: 'none' }}>
                <table className={styles.diffTable}>
                  <thead>
                    <tr>
                      <th className="diffLabel">字段</th>
                      <th>上次通过版本</th>
                      <th>本次提交内容</th>
                    </tr>
                  </thead>
                  <tbody>
                    {detail.fields.map((f) => (
                      <tr key={f.label} className={f.changed ? styles.diffChanged : ''}>
                        <td className={styles.diffLabel}>
                          {f.label}
                          {f.changed && (
                            <span className="badge badge-pending" style={{ marginLeft: 6 }}>
                              有变更
                            </span>
                          )}
                        </td>
                        <td className={styles.diffBefore}>
                          <FieldValue value={f.before} />
                        </td>
                        <td className={styles.diffAfter}>
                          <FieldValue value={f.after} />
                        </td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            )}

            <h4 className={local.sectionTitle}>审核记录</h4>
            <div style={{ maxHeight: 200, overflowY: 'auto' }}>
              {detail.history.length === 0 ? (
                <div className="text-sm text-muted">暂无审核记录</div>
              ) : (
                <ul style={{ listStyle: 'none', display: 'flex', flexDirection: 'column', gap: 8 }}>
                  {detail.history.map((log) => (
                    <li key={log.id} className={local.historyItem}>
                      <span className={`badge ${ACTION_BADGE[log.action] || 'badge-gray'}`}>
                        {log.actionLabel}
                      </span>
                      <span className="text-sm">
                        {log.fromStatusLabel} → {log.toStatusLabel}
                      </span>
                      <span className="text-xs text-muted">by {log.operatorName}</span>
                      <span className="text-xs text-muted" style={{ marginLeft: 'auto' }}>
                        {formatDateTime(log.createdAt)}
                      </span>
                      {log.reason && (
                        <div className="text-sm" style={{ width: '100%', color: 'var(--ink-2)' }}>
                          原因：{log.reason}
                        </div>
                      )}
                    </li>
                  ))}
                </ul>
              )}
            </div>

            {detail.status === 'PENDING' && (
              <div className={local.decision}>
                <div className="field" style={{ marginBottom: 10 }}>
                  <label className="field-label">
                    审核意见{' '}
                    <span className="text-xs text-muted">（通过时可选，驳回时必填，最多 200 字）</span>
                  </label>
                  <textarea
                    className="textarea"
                    maxLength={200}
                    placeholder="请填写审核意见或驳回原因…"
                    value={reason}
                    onChange={(e) => setReason(e.target.value)}
                    style={{ minHeight: 72 }}
                  />
                  <div className="hint">
                    <span>驳回后编辑可修改并重新提交；通过后将首次发布或重新发布。</span>
                    <span>{reason.length} / 200</span>
                  </div>
                </div>
                <div className="flex" style={{ justifyContent: 'flex-end' }}>
                  <Link
                    href={`/admin/${detail.type === 'ITEM' ? 'items' : detail.type === 'INHERITOR' ? 'inheritors' : 'exhibitions'}/${detail.contentId}`}
                    className="btn btn-outline btn-sm"
                  >
                    查看完整内容
                  </Link>
                  <button
                    className="btn btn-danger-outline"
                    disabled={!!deciding}
                    onClick={() => decide('reject')}
                  >
                    {deciding === 'reject' ? '驳回中…' : '驳回'}
                  </button>
                  <button
                    className="btn btn-primary"
                    disabled={!!deciding}
                    onClick={() => decide('approve')}
                  >
                    {deciding === 'approve' ? '通过中…' : '审核通过'}
                  </button>
                </div>
              </div>
            )}

            {detail.status !== 'PENDING' && (
              <div className="alert alert-info mt-16">
                当前内容状态为「{detail.statusLabel}」，无需在此继续审核。
                {detail.status === 'PUBLISHED' && (
                  <>
                    {' '}
                    如需下架，请前往对应的
                    <Link
                      href={`/admin/${detail.type === 'ITEM' ? 'items' : detail.type === 'INHERITOR' ? 'inheritors' : 'exhibitions'}/${detail.contentId}`}
                      style={{ color: 'var(--primary)', fontWeight: 600 }}
                    >
                      内容管理页
                    </Link>
                    操作。
                  </>
                )}
              </div>
            )}
          </div>
        )}
      </Modal>
    </div>
  );
}
