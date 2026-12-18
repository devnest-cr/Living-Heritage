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
  AdminInheritorDetail,
  AuditLogView,
  HeritageLevel,
  RelatedItemView,
} from '@/lib/types';
import {
  HERITAGE_LEVEL_LABELS,
  HERITAGE_LEVEL_OPTIONS,
  formatDateTime,
} from '@/lib/utils';
import {
  createInheritor,
  deleteAdminContent,
  getAdminInheritor,
  getContentAuditLogs,
  offlineAdminContent,
  submitAdminContent,
  updateInheritor,
} from '@/services/admin';
import styles from '../../admin.module.css';

export default function InheritorEditor({ id }: { id: string }) {
  const isCreate = id === 'create';
  const router = useRouter();
  const [role, setRole] = useState('');
  const [myId, setMyId] = useState<number | null>(null);
  const [detail, setDetail] = useState<AdminInheritorDetail | null>(null);
  const [logs, setLogs] = useState<AuditLogView[]>([]);
  const [loading, setLoading] = useState(!isCreate);
  const [loadError, setLoadError] = useState('');

  const [name, setName] = useState('');
  const [level, setLevel] = useState<HeritageLevel | ''>('');
  const [region, setRegion] = useState('');
  const [birthYear, setBirthYear] = useState('');
  const [summary, setSummary] = useState('');
  const [content, setContent] = useState('');
  const [linkedItems, setLinkedItems] = useState<RelatedItemView[]>([]);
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

  const fill = (d: AdminInheritorDetail) => {
    setDetail(d);
    setName(d.name || '');
    setLevel(d.level || '');
    setRegion(d.region || '');
    setBirthYear(d.birthYear ? String(d.birthYear) : '');
    setSummary(d.summary || '');
    setContent(d.content || '');
    setLinkedItems(d.items || []);
    setVersion(d.version);
  };

  const loadLogs = useCallback(async (cid: number) => {
    try {
      setLogs(await getContentAuditLogs('INHERITOR', cid));
    } catch {
      setLogs([]);
    }
  }, []);

  useEffect(() => {
    if (isCreate) return;
    queueMicrotask(() => {
      const cid = Number(id);
      if (!cid || Number.isNaN(cid)) {
        setLoadError('无效的传承人 ID');
        setLoading(false);
        return;
      }
      setLoading(true);
      getAdminInheritor(cid)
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

  const handleSave = async () => {
    if (!name.trim()) {
      toast.error('请填写传承人姓名');
      return;
    }
    if (name.trim().length > 50) {
      toast.error('姓名最多 50 个字符');
      return;
    }
    let year: number | null = null;
    if (birthYear.trim()) {
      year = Number(birthYear);
      if (!Number.isInteger(year) || year < 1850 || year > 2100) {
        toast.error('出生年份需为 1850–2100 之间的整数');
        return;
      }
    }
    const payload = {
      name: name.trim(),
      level: level || null,
      region: region.trim(),
      birthYear: year,
      summary: summary.trim(),
      content,
      itemIds: linkedItems.map((i) => i.id),
    };
    setSaving(true);
    try {
      if (isCreate) {
        const res = await createInheritor(payload);
        toast.success('创建成功，已保存为草稿');
        router.replace(`/admin/inheritors/${res.id}`);
      } else {
        const res = await updateInheritor(Number(id), { ...payload, version });
        const movedBack = status === 'REJECTED' || status === 'OFFLINE';
        fill(res);
        loadLogs(res.id);
        toast.success(movedBack ? '保存成功，内容已回到草稿，可重新提交审核' : '保存成功');
      }
    } catch (err) {
      toast.error(err instanceof Error ? err.message : '保存失败');
      if (!isCreate) {
        getAdminInheritor(Number(id))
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
      const res = await submitAdminContent<AdminInheritorDetail>('INHERITOR', detail.id);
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
    if (!(await confirmDialog({ title: '删除传承人', message: `确定删除传承人「${detail.name}」吗？此操作不可恢复。`, confirmText: '删除', danger: true }))) return;
    try {
      await deleteAdminContent('INHERITOR', detail.id);
      toast.success('已删除');
      router.push('/admin/inheritors');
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
      const res = await offlineAdminContent<AdminInheritorDetail>(
        'INHERITOR',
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
        传承人信息加载中…
      </div>
    );
  }

  if (loadError) {
    return (
      <div className={styles.panel} style={{ textAlign: 'center', padding: 40 }}>
        <h2 style={{ fontSize: 19, marginBottom: 8 }}>无法打开该传承人</h2>
        <p className="text-muted mb-16">{loadError}</p>
        <Link href="/admin/inheritors" className="btn btn-primary btn-sm">
          返回传承人列表
        </Link>
      </div>
    );
  }

  return (
    <div>
      <div className={styles.head}>
        <div>
          <h1 className={styles.title}>{isCreate ? '新建传承人' : editable ? '编辑传承人' : '查看传承人'}</h1>
          <div className={styles.subtitle}>
            {isCreate
              ? '填写传承人基本信息、生平介绍，并关联代表性展品'
              : `传承人 ID #${detail?.id}`}
          </div>
        </div>
        <div className={styles.actions}>
          <Link href="/admin/inheritors" className="btn btn-outline btn-sm">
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
              姓名 <span className="req">*</span>
            </label>
            <input
              className="input"
              value={name}
              maxLength={50}
              disabled={!editable}
              placeholder="请输入传承人姓名，最多 50 个字符"
              onChange={(e) => setName(e.target.value)}
            />
            <div className="hint">
              <span>必填</span>
              <span>{name.length} / 50</span>
            </div>
          </div>

          <div className="form-row-3">
            <div className="field">
              <label className="field-label">保护级别</label>
              <select
                className="select"
                value={level}
                disabled={!editable}
                onChange={(e) => setLevel(e.target.value as HeritageLevel | '')}
              >
                <option value="">请选择</option>
                {HERITAGE_LEVEL_OPTIONS.map((lv) => (
                  <option key={lv} value={lv}>
                    {HERITAGE_LEVEL_LABELS[lv]}
                  </option>
                ))}
              </select>
            </div>
            <div className="field">
              <label className="field-label">地区</label>
              <input
                className="input"
                value={region}
                maxLength={32}
                disabled={!editable}
                placeholder="如：江苏省苏州市"
                onChange={(e) => setRegion(e.target.value)}
              />
            </div>
            <div className="field">
              <label className="field-label">出生年份</label>
              <input
                className="input"
                type="number"
                min={1850}
                max={2100}
                value={birthYear}
                disabled={!editable}
                placeholder="如：1948"
                onChange={(e) => setBirthYear(e.target.value)}
              />
            </div>
          </div>

          <h2 className={styles.sectionTitle}>内容</h2>
          <div className="field">
            <label className="field-label">人物简介</label>
            <textarea
              className="textarea"
              value={summary}
              maxLength={500}
              disabled={!editable}
              placeholder="简要介绍传承人的从艺经历与代表技艺…"
              onChange={(e) => setSummary(e.target.value)}
            />
            <div className="hint">
              <span>展示在列表卡片与详情页顶部</span>
              <span>{summary.length} / 500</span>
            </div>
          </div>

          <div className="field">
            <label className="field-label">生平事迹</label>
            {editable ? (
              <RichTextEditor value={content} onChange={setContent} />
            ) : (
              <div className="card card-pad prose" style={{ minHeight: 160 }}>
                {content ? (
                  <div dangerouslySetInnerHTML={{ __html: content }} />
                ) : (
                  <span className="text-muted">暂无生平介绍</span>
                )}
              </div>
            )}
          </div>

          <h2 className={styles.sectionTitle}>关联展品</h2>
          <div className="field">
            <label className="field-label">
              代表性展品（{linkedItems.length} / 50）
            </label>
            {linkedItems.length === 0 ? (
              <div className="text-sm text-muted" style={{ padding: '8px 0' }}>
                暂未关联展品
              </div>
            ) : (
              <div style={{ display: 'flex', flexDirection: 'column', gap: 8 }}>
                {linkedItems.map((item) => (
                  <div
                    key={item.id}
                    style={{
                      display: 'flex',
                      alignItems: 'center',
                      gap: 10,
                      padding: '8px 12px',
                      border: '1px solid var(--line)',
                      borderRadius: 9,
                      background: 'var(--surface-2)',
                    }}
                  >
                    <span style={{ fontWeight: 500, fontSize: 14 }}>{item.name}</span>
                    <StatusBadge status={item.status} label={item.statusLabel} />
                    <span className="text-xs text-muted">ID #{item.id}</span>
                    {editable && (
                      <button
                        type="button"
                        className="btn btn-ghost btn-sm"
                        style={{ marginLeft: 'auto', color: 'var(--err)' }}
                        onClick={() =>
                          setLinkedItems((prev) => prev.filter((i) => i.id !== item.id))
                        }
                      >
                        移除
                      </button>
                    )}
                  </div>
                ))}
              </div>
            )}
            {editable && (
              <button
                type="button"
                className="btn btn-outline btn-sm mt-12"
                disabled={linkedItems.length >= 50}
                onClick={() => setPickerOpen(true)}
              >
                ＋ 添加关联展品
              </button>
            )}
            <div className="hint">
              <span>保存时按此列表整体覆盖；新加入的展品必须已发布，已关联但下架的展品会保留并标记状态。</span>
            </div>
          </div>

          <div className={styles.formFooter}>
            {editable && (
              <button className="btn btn-primary" onClick={handleSave} disabled={saving}>
                {saving ? '保存中…' : isCreate ? '创建传承人' : '保存修改'}
              </button>
            )}
            {canSubmit && (
              <button className="btn btn-gold" onClick={handleSubmit} disabled={submitting}>
                {submitting ? '提交中…' : '提交审核'}
              </button>
            )}
            {canOffline && (
              <button className="btn btn-danger-outline" onClick={() => setOfflineOpen(true)}>
                下架传承人
              </button>
            )}
            {canDelete && (
              <button className="btn btn-danger-outline" onClick={handleDelete}>
                删除草稿
              </button>
            )}
            <Link href="/admin/inheritors" className="btn btn-outline">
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
        excludeIds={linkedItems.map((i) => i.id)}
        title="添加关联展品"
        onPick={(item) => {
          setLinkedItems((prev) => [
            ...prev,
            { id: item.id, name: item.name, status: 'PUBLISHED', statusLabel: '已发布' },
          ]);
        }}
      />

      <Modal
        open={offlineOpen}
        onClose={() => !offlineBusy && setOfflineOpen(false)}
        title="下架传承人"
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
        <p className="mb-12">下架后前台将不再展示该传承人，编辑修改后可重新提交审核。</p>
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
