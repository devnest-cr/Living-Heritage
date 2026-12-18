'use client';

import Link from 'next/link';
import { useRouter } from 'next/navigation';
import { useCallback, useEffect, useState } from 'react';
import { confirmDialog } from '@/components/Confirm';
import AuditLogList from '@/components/AuditLogList';
import ItemPickerModal from '@/components/ItemPickerModal';
import Modal from '@/components/Modal';
import RichTextEditor from '@/components/RichTextEditor';
import StatusBadge from '@/components/StatusBadge';
import { toast } from '@/components/Toast';
import { getCurrentUser } from '@/lib/auth';
import {
  AdminExhibitionDetail,
  AuditLogView,
  ContentStatus,
} from '@/lib/types';
import { formatDateTime } from '@/lib/utils';
import {
  createExhibition,
  deleteAdminContent,
  getAdminExhibition,
  getContentAuditLogs,
  offlineAdminContent,
  submitAdminContent,
  updateExhibition,
} from '@/services/admin';
import styles from '../../admin.module.css';

interface StopDraft {
  itemId: number;
  name: string;
  status?: ContentStatus;
  statusLabel?: string;
  note: string;
}

export default function ExhibitionEditor({ id }: { id: string }) {
  const isCreate = id === 'create';
  const router = useRouter();
  const [role, setRole] = useState('');
  const [myId, setMyId] = useState<number | null>(null);
  const [detail, setDetail] = useState<AdminExhibitionDetail | null>(null);
  const [logs, setLogs] = useState<AuditLogView[]>([]);
  const [loading, setLoading] = useState(!isCreate);
  const [loadError, setLoadError] = useState('');

  const [name, setName] = useState('');
  const [subtitle, setSubtitle] = useState('');
  const [summary, setSummary] = useState('');
  const [content, setContent] = useState('');
  const [startDate, setStartDate] = useState('');
  const [endDate, setEndDate] = useState('');
  const [stops, setStops] = useState<StopDraft[]>([]);
  const [version, setVersion] = useState<number | undefined>(undefined);

  const [pickerOpen, setPickerOpen] = useState(false);
  const [saving, setSaving] = useState(false);
  const [submitting, setSubmitting] = useState(false);
  const [offlineOpen, setOfflineOpen] = useState(false);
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

  const fill = (d: AdminExhibitionDetail) => {
    setDetail(d);
    setName(d.name || '');
    setSubtitle(d.subtitle || '');
    setSummary(d.summary || '');
    setContent(d.content || '');
    setStartDate(d.startDate || '');
    setEndDate(d.endDate || '');
    const sorted = [...(d.items || [])].sort((a, b) => (a.sortOrder ?? 0) - (b.sortOrder ?? 0));
    setStops(
      sorted.map((i) => ({
        itemId: i.itemId,
        name: i.name,
        status: i.status,
        statusLabel: i.statusLabel,
        note: i.note || '',
      }))
    );
    setVersion(d.version);
  };

  const loadLogs = useCallback(async (cid: number) => {
    try {
      setLogs(await getContentAuditLogs('EXHIBITION', cid));
    } catch {
      setLogs([]);
    }
  }, []);

  useEffect(() => {
    if (isCreate) return;
    queueMicrotask(() => {
      const cid = Number(id);
      if (!cid || Number.isNaN(cid)) {
        setLoadError('无效的展览 ID');
        setLoading(false);
        return;
      }
      setLoading(true);
      getAdminExhibition(cid)
        .then((d) => {
          fill(d);
          void loadLogs(cid);
        })
        .catch((err) => setLoadError(err instanceof Error ? err.message : '加载失败'))
        .finally(() => setLoading(false));
    });
  }, [id, isCreate, loadLogs]);

  const isEditor = role === 'EDITOR';
  const status = detail?.status;
  const isOwner = isCreate || (detail != null && myId !== null && detail.creatorId === myId);
  const editable =
    isEditor &&
    isOwner &&
    (isCreate || status === 'DRAFT' || status === 'REJECTED' || status === 'OFFLINE');
  const canOffline = (role === 'AUDITOR' || role === 'ADMIN') && status === 'PUBLISHED';
  const canDelete =
    isEditor &&
    isOwner &&
    !isCreate &&
    (status === 'DRAFT' || status === 'REJECTED') &&
    !detail?.publishedAt;
  const canSubmit = isEditor && isOwner && !isCreate && status === 'DRAFT';
  const lastReject = logs.find((l) => l.action === 'REJECT' && l.reason);

  const moveStop = (index: number, delta: number) => {
    setStops((prev) => {
      const target = index + delta;
      if (target < 0 || target >= prev.length) return prev;
      const next = [...prev];
      [next[index], next[target]] = [next[target], next[index]];
      return next;
    });
  };

  const updateNote = (index: number, note: string) => {
    setStops((prev) => prev.map((s, i) => (i === index ? { ...s, note } : s)));
  };

  const handleSave = async () => {
    if (!name.trim()) {
      toast.error('请填写展览名称');
      return;
    }
    if (name.trim().length > 100) {
      toast.error('展览名称最多 100 个字符');
      return;
    }
    if (startDate && endDate && startDate > endDate) {
      toast.error('结束日期不能早于开始日期');
      return;
    }
    const payload = {
      name: name.trim(),
      subtitle: subtitle.trim(),
      summary: summary.trim(),
      content,
      startDate: startDate || null,
      endDate: endDate || null,
      items: stops.map((s) => ({ itemId: s.itemId, note: s.note.trim() || null })),
    };
    setSaving(true);
    try {
      if (isCreate) {
        const res = await createExhibition(payload);
        toast.success('创建成功，已保存为草稿');
        router.replace(`/admin/exhibitions/${res.id}`);
      } else {
        const res = await updateExhibition(Number(id), { ...payload, version });
        const movedBack = status === 'REJECTED' || status === 'OFFLINE';
        fill(res);
        loadLogs(res.id);
        toast.success(movedBack ? '保存成功，内容已回到草稿，可重新提交审核' : '保存成功');
      }
    } catch (err) {
      toast.error(err instanceof Error ? err.message : '保存失败');
      if (!isCreate) {
        getAdminExhibition(Number(id))
          .then((d) => {
            fill(d);
            loadLogs(d.id);
          })
          .catch(() => undefined);
      }
    } finally {
      setSaving(false);
    }
  };

  const handleSubmit = async () => {
    if (!detail) return;
    if (!(await confirmDialog({ title: '提交审核', message: '确定提交审核吗？提交后内容将不可修改，直至审核完成。', confirmText: '提交审核' }))) return;
    setSubmitting(true);
    try {
      const res = await submitAdminContent<AdminExhibitionDetail>('EXHIBITION', detail.id);
      fill(res);
      loadLogs(res.id);
      toast.success('已提交审核');
    } catch (err) {
      toast.error(err instanceof Error ? err.message : '提交失败');
    } finally {
      setSubmitting(false);
    }
  };

  const handleDelete = async () => {
    if (!detail) return;
    if (!(await confirmDialog({ title: '删除展览', message: `确定删除展览「${detail.name}」吗？此操作不可恢复。`, confirmText: '删除', danger: true }))) return;
    try {
      await deleteAdminContent('EXHIBITION', detail.id);
      toast.success('已删除');
      router.push('/admin/exhibitions');
    } catch (err) {
      toast.error(err instanceof Error ? err.message : '删除失败');
    }
  };

  const confirmOffline = async () => {
    if (!detail) return;
    if (offlineReason.length > 200) {
      toast.error('下架原因最多 200 个字符');
      return;
    }
    setOfflineBusy(true);
    try {
      const res = await offlineAdminContent<AdminExhibitionDetail>(
        'EXHIBITION',
        detail.id,
        offlineReason.trim() || undefined
      );
      fill(res);
      loadLogs(res.id);
      setOfflineOpen(false);
      setOfflineReason('');
      toast.success('已下架');
    } catch (err) {
      toast.error(err instanceof Error ? err.message : '下架失败');
    } finally {
      setOfflineBusy(false);
    }
  };

  if (loading) {
    return (
      <div className="loading-block">
        <span className="spinner" />
        展览加载中…
      </div>
    );
  }

  if (loadError) {
    return (
      <div className={styles.panel} style={{ textAlign: 'center', padding: 40 }}>
        <h2 style={{ fontSize: 19, marginBottom: 8 }}>无法打开该展览</h2>
        <p className="text-muted mb-16">{loadError}</p>
        <Link href="/admin/exhibitions" className="btn btn-primary btn-sm">
          返回展览列表
        </Link>
      </div>
    );
  }

  return (
    <div>
      <div className={styles.head}>
        <div>
          <h1 className={styles.title}>{isCreate ? '新建展览' : editable ? '编辑展览' : '查看展览'}</h1>
          <div className={styles.subtitle}>
            {isCreate
              ? '填写展览信息，并按展出顺序编排展品与解说'
              : `展览 ID #${detail?.id}`}
          </div>
        </div>
        <div className={styles.actions}>
          <Link href="/admin/exhibitions" className="btn btn-outline btn-sm">
            ← 返回列表
          </Link>
        </div>
      </div>

      {lastReject && (status === 'REJECTED' || status === 'DRAFT' || status === 'PENDING') && (
        <div className="alert alert-error mb-16">
          <strong>最近一次审核驳回：</strong>
          {lastReject.reason}（{lastReject.operatorName} · {formatDateTime(lastReject.createdAt)}）
        </div>
      )}

      <div className={styles.editorLayout}>
        <div className={styles.formPanel}>
          <h2 className={styles.sectionTitle}>基本信息</h2>
          <div className="field">
            <label className="field-label">
              展览名称 <span className="req">*</span>
            </label>
            <input
              className="input"
              value={name}
              maxLength={100}
              disabled={!editable}
              placeholder="请输入展览名称，最多 100 个字符"
              onChange={(e) => setName(e.target.value)}
            />
            <div className="hint">
              <span>必填</span>
              <span>{name.length} / 100</span>
            </div>
          </div>

          <div className="field">
            <label className="field-label">副标题</label>
            <input
              className="input"
              value={subtitle}
              maxLength={100}
              disabled={!editable}
              placeholder="如：传统手工艺专题展"
              onChange={(e) => setSubtitle(e.target.value)}
            />
          </div>

          <div className="form-row">
            <div className="field">
              <label className="field-label">开始日期</label>
              <input
                className="input"
                type="date"
                value={startDate}
                disabled={!editable}
                onChange={(e) => setStartDate(e.target.value)}
              />
            </div>
            <div className="field">
              <label className="field-label">结束日期</label>
              <input
                className="input"
                type="date"
                value={endDate}
                disabled={!editable}
                onChange={(e) => setEndDate(e.target.value)}
              />
            </div>
          </div>

          <h2 className={styles.sectionTitle}>内容</h2>
          <div className="field">
            <label className="field-label">展览简介</label>
            <textarea
              className="textarea"
              value={summary}
              maxLength={500}
              disabled={!editable}
              placeholder="简要介绍展览主题、策展思路与看点…"
              onChange={(e) => setSummary(e.target.value)}
            />
            <div className="hint">
              <span>展示在列表卡片与详情页顶部</span>
              <span>{summary.length} / 500</span>
            </div>
          </div>

          <div className="field">
            <label className="field-label">展览正文</label>
            {editable ? (
              <RichTextEditor value={content} onChange={setContent} />
            ) : (
              <div className="card card-pad prose" style={{ minHeight: 160 }}>
                {content ? (
                  <div dangerouslySetInnerHTML={{ __html: content }} />
                ) : (
                  <span className="text-muted">暂无展览正文</span>
                )}
              </div>
            )}
          </div>

          <h2 className={styles.sectionTitle}>展品编排（{stops.length} / 100）</h2>
          <div className="field">
            {stops.length === 0 ? (
              <div className="text-sm text-muted" style={{ padding: '8px 0' }}>
                暂未编排展品。展品数组顺序即展出顺序。
              </div>
            ) : (
              <div style={{ display: 'flex', flexDirection: 'column', gap: 10 }}>
                {stops.map((stop, index) => (
                  <div
                    key={stop.itemId}
                    style={{
                      border: '1px solid var(--line)',
                      borderRadius: 10,
                      padding: '10px 12px',
                      background: 'var(--surface-2)',
                    }}
                  >
                    <div className="flex flex-wrap" style={{ gap: 8 }}>
                      <span className="badge badge-red">{index + 1}</span>
                      <span style={{ fontWeight: 600, fontSize: 14 }}>{stop.name}</span>
                      {stop.status && <StatusBadge status={stop.status} label={stop.statusLabel} />}
                      <span className="text-xs text-muted">ID #{stop.itemId}</span>
                      {editable && (
                        <div className="table-actions" style={{ marginLeft: 'auto' }}>
                          <button
                            type="button"
                            className="btn btn-outline btn-sm"
                            disabled={index === 0}
                            onClick={() => moveStop(index, -1)}
                          >
                            ↑ 上移
                          </button>
                          <button
                            type="button"
                            className="btn btn-outline btn-sm"
                            disabled={index === stops.length - 1}
                            onClick={() => moveStop(index, 1)}
                          >
                            ↓ 下移
                          </button>
                          <button
                            type="button"
                            className="btn btn-ghost btn-sm"
                            style={{ color: 'var(--err)' }}
                            onClick={() => setStops((prev) => prev.filter((_, i) => i !== index))}
                          >
                            移除
                          </button>
                        </div>
                      )}
                    </div>
                    <div className="field" style={{ marginTop: 8, marginBottom: 0 }}>
                      {editable ? (
                        <input
                          className="input"
                          maxLength={500}
                          placeholder="本展品在本展览中的解说（可选，最多 500 字）"
                          value={stop.note}
                          onChange={(e) => updateNote(index, e.target.value)}
                        />
                      ) : (
                        <div className="text-sm text-muted">
                          {stop.note || '（无解说）'}
                        </div>
                      )}
                    </div>
                  </div>
                ))}
              </div>
            )}
            {editable && (
              <button
                type="button"
                className="btn btn-outline btn-sm mt-12"
                disabled={stops.length >= 100}
                onClick={() => setPickerOpen(true)}
              >
                ＋ 添加展品
              </button>
            )}
            <div className="hint">
              <span>
                保存时按此顺序整体覆盖；新加入的展品必须已发布，已编排但下架的展品会保留并标记状态。
              </span>
            </div>
          </div>

          <div className={styles.formFooter}>
            {editable && (
              <button className="btn btn-primary" onClick={handleSave} disabled={saving}>
                {saving ? '保存中…' : isCreate ? '创建展览' : '保存修改'}
              </button>
            )}
            {canSubmit && (
              <button className="btn btn-gold" onClick={handleSubmit} disabled={submitting}>
                {submitting ? '提交中…' : '提交审核'}
              </button>
            )}
            {canOffline && (
              <button className="btn btn-danger-outline" onClick={() => setOfflineOpen(true)}>
                下架展览
              </button>
            )}
            {canDelete && (
              <button className="btn btn-danger-outline" onClick={handleDelete}>
                删除草稿
              </button>
            )}
            <Link href="/admin/exhibitions" className="btn btn-outline">
              {editable ? '取消' : '返回列表'}
            </Link>
          </div>
        </div>

        <aside className={styles.sidePanel}>
          {!isCreate && detail && (
            <div className={styles.panel} style={{ marginBottom: 0 }}>
              <div className={styles.panelHead}>
                <h2 className={styles.panelTitle}>发布信息</h2>
              </div>
              <div className={styles.metaRow}>
                <span className={styles.metaLabel}>状态</span>
                <StatusBadge status={detail.status} label={detail.statusLabel} />
              </div>
              <div className={styles.metaRow}>
                <span className={styles.metaLabel}>版本号</span>
                <span className={styles.metaValue}>v{detail.version}</span>
              </div>
              <div className={styles.metaRow}>
                <span className={styles.metaLabel}>创建者</span>
                <span className={styles.metaValue}>{detail.creatorName}</span>
              </div>
              <div className={styles.metaRow}>
                <span className={styles.metaLabel}>浏览量</span>
                <span className={styles.metaValue}>{detail.viewCount}</span>
              </div>
              <div className={styles.metaRow}>
                <span className={styles.metaLabel}>更新时间</span>
                <span className={styles.metaValue}>{formatDateTime(detail.updatedAt)}</span>
              </div>
              {detail.publishedAt && (
                <div className={styles.metaRow}>
                  <span className={styles.metaLabel}>首次发布</span>
                  <span className={styles.metaValue}>{formatDateTime(detail.publishedAt)}</span>
                </div>
              )}
            </div>
          )}

          {!isCreate && (
            <div className={styles.panel} style={{ marginBottom: 0 }}>
              <div className={styles.panelHead}>
                <h2 className={styles.panelTitle}>审核记录</h2>
                <span className={styles.panelMeta}>{logs.length} 条</span>
              </div>
              <AuditLogList logs={logs} />
            </div>
          )}
        </aside>
      </div>

      <ItemPickerModal
        open={pickerOpen}
        onClose={() => setPickerOpen(false)}
        excludeIds={stops.map((s) => s.itemId)}
        title="添加展览展品"
        onPick={(item) => {
          setStops((prev) => [
            ...prev,
            {
              itemId: item.id,
              name: item.name,
              status: 'PUBLISHED',
              statusLabel: '已发布',
              note: '',
            },
          ]);
        }}
      />

      <Modal
        open={offlineOpen}
        onClose={() => !offlineBusy && setOfflineOpen(false)}
        title="下架展览"
        footer={
          <>
            <button
              className="btn btn-outline"
              onClick={() => setOfflineOpen(false)}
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
        <p className="mb-12">下架后前台将不再展示该展览，编辑修改后可重新提交审核。</p>
        <div className="field">
          <label className="field-label">下架原因（可选，最多 200 字）</label>
          <textarea
            className="textarea"
            maxLength={200}
            value={offlineReason}
            onChange={(e) => setOfflineReason(e.target.value)}
            placeholder="请填写下架原因…"
          />
        </div>
      </Modal>
    </div>
  );
}
