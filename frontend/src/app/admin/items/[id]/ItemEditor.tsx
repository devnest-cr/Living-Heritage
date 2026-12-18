'use client';

import Link from 'next/link';
import { useRouter } from 'next/navigation';
import { useCallback, useEffect, useState } from 'react';
import { confirmDialog } from '@/components/Confirm';
import AuditLogList from '@/components/AuditLogList';
import Modal from '@/components/Modal';
import RichTextEditor from '@/components/RichTextEditor';
import StatusBadge from '@/components/StatusBadge';
import { toast } from '@/components/Toast';
import { getCurrentUser } from '@/lib/auth';
import {
  AdminItemDetail,
  AuditLogView,
  CategoryView,
  HeritageLevel,
} from '@/lib/types';
import { HERITAGE_LEVEL_LABELS, HERITAGE_LEVEL_OPTIONS, formatDateTime } from '@/lib/utils';
import {
  createItem,
  deleteAdminContent,
  getAdminItem,
  getContentAuditLogs,
  offlineAdminContent,
  submitAdminContent,
  updateItem,
} from '@/services/admin';
import { getCategories } from '@/services/content';
import styles from '../../admin.module.css';

export default function ItemEditor({ id }: { id: string }) {
  const isCreate = id === 'create';
  const router = useRouter();
  const [role, setRole] = useState<string>('');
  const [myId, setMyId] = useState<number | null>(null);
  const [categories, setCategories] = useState<CategoryView[]>([]);
  const [detail, setDetail] = useState<AdminItemDetail | null>(null);
  const [logs, setLogs] = useState<AuditLogView[]>([]);
  const [loading, setLoading] = useState(!isCreate);
  const [loadError, setLoadError] = useState('');

  // 表单
  const [name, setName] = useState('');
  const [categoryId, setCategoryId] = useState('');
  const [level, setLevel] = useState<HeritageLevel | ''>('');
  const [region, setRegion] = useState('');
  const [summary, setSummary] = useState('');
  const [content, setContent] = useState('');
  const [version, setVersion] = useState<number | undefined>(undefined);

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
      getCategories().then(setCategories).catch(() => undefined);
    });
  }, []);

  const fill = (d: AdminItemDetail) => {
    setDetail(d);
    setName(d.name || '');
    setCategoryId(d.categoryId ? String(d.categoryId) : '');
    setLevel(d.level || '');
    setRegion(d.region || '');
    setSummary(d.summary || '');
    setContent(d.content || '');
    setVersion(d.version);
  };

  const loadLogs = useCallback(async (itemId: number) => {
    try {
      setLogs(await getContentAuditLogs('ITEM', itemId));
    } catch {
      setLogs([]);
    }
  }, []);

  useEffect(() => {
    if (isCreate) return;
    queueMicrotask(() => {
      const itemId = Number(id);
      if (!itemId || Number.isNaN(itemId)) {
        setLoadError('无效的展品 ID');
        setLoading(false);
        return;
      }
      setLoading(true);
      getAdminItem(itemId)
        .then((d) => {
          fill(d);
          void loadLogs(itemId);
        })
        .catch((err) => {
          setLoadError(err instanceof Error ? err.message : '加载失败');
        })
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
      toast.error('请填写展品名称');
      return;
    }
    if (name.trim().length > 100) {
      toast.error('展品名称最多 100 个字符');
      return;
    }
    const payload = {
      name: name.trim(),
      categoryId: categoryId ? Number(categoryId) : null,
      level: level || null,
      region: region.trim(),
      summary: summary.trim(),
      content,
    };
    setSaving(true);
    try {
      if (isCreate) {
        const res = await createItem(payload);
        toast.success('创建成功，已保存为草稿');
        router.replace(`/admin/items/${res.id}`);
      } else {
        const res = await updateItem(Number(id), { ...payload, version });
        const movedBack = status === 'REJECTED' || status === 'OFFLINE';
        fill(res);
        loadLogs(res.id);
        toast.success(movedBack ? '保存成功，内容已回到草稿，可重新提交审核' : '保存成功');
      }
    } catch (err) {
      toast.error(err instanceof Error ? err.message : '保存失败');
      if (!isCreate) {
        // 409 版本冲突：重新拉取最新数据
        getAdminItem(Number(id))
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
      const res = await submitAdminContent<AdminItemDetail>('ITEM', detail.id);
      fill(res);
      loadLogs(res.id);
      toast.success('已提交审核，请等待审核员处理');
    } catch (err) {
      toast.error(err instanceof Error ? err.message : '提交失败');
    } finally {
      setSubmitting(false);
    }
  };

  const handleDelete = async () => {
    if (!detail) return;
    if (!(await confirmDialog({ title: '删除展品', message: `确定删除展品「${detail.name}」吗？此操作不可恢复。`, confirmText: '删除', danger: true }))) return;
    try {
      await deleteAdminContent('ITEM', detail.id);
      toast.success('已删除');
      router.push('/admin/items');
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
      const res = await offlineAdminContent<AdminItemDetail>(
        'ITEM',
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
        展品加载中…
      </div>
    );
  }

  if (loadError) {
    return (
      <div className={styles.panel} style={{ textAlign: 'center', padding: 40 }}>
        <h2 style={{ fontSize: 19, marginBottom: 8 }}>无法打开该展品</h2>
        <p className="text-muted mb-16">{loadError}</p>
        <Link href="/admin/items" className="btn btn-primary btn-sm">
          返回展品列表
        </Link>
      </div>
    );
  }

  return (
    <div>
      <div className={styles.head}>
        <div>
          <h1 className={styles.title}>{isCreate ? '新建展品' : editable ? '编辑展品' : '查看展品'}</h1>
          <div className={styles.subtitle}>
            {isCreate
              ? '填写展品基本信息与详细介绍，保存为草稿后可提交审核'
              : `展品 ID #${detail?.id}`}
          </div>
        </div>
        <div className={styles.actions}>
          <Link href="/admin/items" className="btn btn-outline btn-sm">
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
              展品名称 <span className="req">*</span>
            </label>
            <input
              className="input"
              value={name}
              maxLength={100}
              disabled={!editable}
              placeholder="请输入展品名称，最多 100 个字符"
              onChange={(e) => setName(e.target.value)}
            />
            <div className="hint">
              <span>必填</span>
              <span>{name.length} / 100</span>
            </div>
          </div>

          <div className="form-row">
            <div className="field">
              <label className="field-label">分类</label>
              <select
                className="select"
                value={categoryId}
                disabled={!editable}
                onChange={(e) => setCategoryId(e.target.value)}
              >
                <option value="">请选择分类</option>
                {categories.map((c) => (
                  <option key={c.id} value={c.id}>
                    {c.name}
                  </option>
                ))}
                {detail?.categoryId &&
                  !categories.some((c) => c.id === detail.categoryId) && (
                    <option value={detail.categoryId}>{detail.categoryName || '当前分类'}</option>
                  )}
              </select>
            </div>
            <div className="field">
              <label className="field-label">保护级别</label>
              <select
                className="select"
                value={level}
                disabled={!editable}
                onChange={(e) => setLevel(e.target.value as HeritageLevel | '')}
              >
                <option value="">请选择保护级别</option>
                {HERITAGE_LEVEL_OPTIONS.map((lv) => (
                  <option key={lv} value={lv}>
                    {HERITAGE_LEVEL_LABELS[lv]}
                  </option>
                ))}
              </select>
            </div>
          </div>

          <div className="field">
            <label className="field-label">流布地区</label>
            <input
              className="input"
              value={region}
              maxLength={32}
              disabled={!editable}
              placeholder="如：浙江省杭州市，最多 32 个字符"
              onChange={(e) => setRegion(e.target.value)}
            />
            <div className="hint">
              <span />
              <span>{region.length} / 32</span>
            </div>
          </div>

          <h2 className={styles.sectionTitle}>内容</h2>
          <div className="field">
            <label className="field-label">展品简介</label>
            <textarea
              className="textarea"
              value={summary}
              maxLength={500}
              disabled={!editable}
              placeholder="简要介绍展品的历史渊源、工艺特色与代表价值…"
              onChange={(e) => setSummary(e.target.value)}
            />
            <div className="hint">
              <span>展示在列表卡片与详情页顶部</span>
              <span>{summary.length} / 500</span>
            </div>
          </div>

          <div className="field">
            <label className="field-label">详细介绍</label>
            {editable ? (
              <RichTextEditor value={content} onChange={setContent} />
            ) : (
              <div className="card card-pad prose" style={{ minHeight: 160 }}>
                {content ? (
                  <div dangerouslySetInnerHTML={{ __html: content }} />
                ) : (
                  <span className="text-muted">暂无详细介绍</span>
                )}
              </div>
            )}
          </div>

          <div className={styles.formFooter}>
            {editable && (
              <button className="btn btn-primary" onClick={handleSave} disabled={saving}>
                {saving ? '保存中…' : isCreate ? '创建展品' : '保存修改'}
              </button>
            )}
            {canSubmit && (
              <button className="btn btn-gold" onClick={handleSubmit} disabled={submitting}>
                {submitting ? '提交中…' : '提交审核'}
              </button>
            )}
            {canOffline && (
              <button className="btn btn-danger-outline" onClick={() => setOfflineOpen(true)}>
                下架展品
              </button>
            )}
            {canDelete && (
              <button className="btn btn-danger-outline" onClick={handleDelete}>
                删除草稿
              </button>
            )}
            <Link href="/admin/items" className="btn btn-outline">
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
                <span className={styles.metaLabel}>创建时间</span>
                <span className={styles.metaValue}>{formatDateTime(detail.createdAt)}</span>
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

      <Modal
        open={offlineOpen}
        onClose={() => !offlineBusy && setOfflineOpen(false)}
        title="下架展品"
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
        <p className="mb-12">下架后前台将不再展示该展品，编辑修改后可重新提交审核。</p>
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
