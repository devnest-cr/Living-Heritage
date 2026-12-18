'use client';

import { useCallback, useEffect, useState } from 'react';
import { confirmDialog } from '@/components/Confirm';
import Modal from '@/components/Modal';
import { toast } from '@/components/Toast';
import { AdminCategoryView } from '@/lib/types';
import { formatDateTime } from '@/lib/utils';
import {
  createCategory,
  deleteCategory,
  getAdminCategories,
  updateCategory,
  updateCategoryStatus,
} from '@/services/admin';
import styles from '../admin.module.css';

export default function AdminCategoriesPage() {
  const [list, setList] = useState<AdminCategoryView[]>([]);
  const [loading, setLoading] = useState(true);
  const [busyId, setBusyId] = useState<number | null>(null);

  const [modalOpen, setModalOpen] = useState(false);
  const [editing, setEditing] = useState<AdminCategoryView | null>(null);
  const [name, setName] = useState('');
  const [description, setDescription] = useState('');
  const [sortOrder, setSortOrder] = useState('0');
  const [formError, setFormError] = useState('');
  const [saving, setSaving] = useState(false);

  const load = useCallback(async () => {
    setLoading(true);
    try {
      setList(await getAdminCategories());
    } catch (err) {
      toast.error(err instanceof Error ? err.message : '加载失败');
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    queueMicrotask(() => {
      void load();
    });
  }, [load]);

  const openCreate = () => {
    setEditing(null);
    setName('');
    setDescription('');
    setSortOrder('0');
    setFormError('');
    setModalOpen(true);
  };

  const openEdit = (cat: AdminCategoryView) => {
    setEditing(cat);
    setName(cat.name);
    setDescription(cat.description || '');
    setSortOrder(String(cat.sortOrder ?? 0));
    setFormError('');
    setModalOpen(true);
  };

  const submit = async (e: React.FormEvent) => {
    e.preventDefault();
    setFormError('');
    if (!name.trim()) {
      setFormError('请填写分类名称');
      return;
    }
    if (name.trim().length > 32) {
      setFormError('分类名称最多 32 个字符');
      return;
    }
    if (description.trim().length > 200) {
      setFormError('分类描述最多 200 个字符');
      return;
    }
    const order = Number(sortOrder || 0);
    if (!Number.isInteger(order) || order < 0 || order > 9999) {
      setFormError('排序值需为 0–9999 之间的整数');
      return;
    }
    const payload = {
      name: name.trim(),
      description: description.trim(),
      sortOrder: order,
    };
    setSaving(true);
    try {
      if (editing) {
        await updateCategory(editing.id, payload);
        toast.success('分类已更新');
      } else {
        await createCategory(payload);
        toast.success('分类已创建');
      }
      setModalOpen(false);
      load();
    } catch (err) {
      setFormError(err instanceof Error ? err.message : '保存失败');
    } finally {
      setSaving(false);
    }
  };

  const handleToggle = async (cat: AdminCategoryView) => {
    setBusyId(cat.id);
    try {
      await updateCategoryStatus(cat.id, !cat.enabled);
      toast.success(cat.enabled ? '分类已停用' : '分类已启用');
      load();
    } catch (err) {
      toast.error(err instanceof Error ? err.message : '操作失败');
    } finally {
      setBusyId(null);
    }
  };

  const handleDelete = async (cat: AdminCategoryView) => {
    const ok = await confirmDialog({
      title: '删除分类',
      message: `确定删除分类「${cat.name}」吗？若该分类下仍有展品将无法删除。`,
      confirmText: '删除',
      danger: true,
    });
    if (!ok) return;
    setBusyId(cat.id);
    try {
      await deleteCategory(cat.id);
      toast.success('分类已删除');
      load();
    } catch (err) {
      toast.error(err instanceof Error ? err.message : '删除失败');
    } finally {
      setBusyId(null);
    }
  };

  return (
    <div>
      <div className={styles.head}>
        <div>
          <h1 className={styles.title}>分类字典</h1>
          <div className={styles.subtitle}>
            维护展品的非遗门类：名称、描述、排序与启停状态；停用后前台不再展示该分类
          </div>
        </div>
        <div className={styles.actions}>
          <button className="btn btn-primary btn-sm" onClick={openCreate}>
            ＋ 新建分类
          </button>
        </div>
      </div>

      {loading ? (
        <div className="loading-block">
          <span className="spinner" />
          分类加载中…
        </div>
      ) : list.length === 0 ? (
        <div className="empty">
          <div className="empty-icon">☰</div>
          <div className="empty-title">暂无分类</div>
        </div>
      ) : (
        <div className="table-wrap">
          <table className="data-table">
            <thead>
              <tr>
                <th>排序</th>
                <th>分类名称</th>
                <th>描述</th>
                <th>状态</th>
                <th>更新时间</th>
                <th>操作</th>
              </tr>
            </thead>
            <tbody>
              {[...list]
                .sort((a, b) => a.sortOrder - b.sortOrder || a.id - b.id)
                .map((cat) => (
                  <tr key={cat.id}>
                    <td>
                      <span className="badge badge-gold">{cat.sortOrder}</span>
                    </td>
                    <td>
                      <span style={{ fontWeight: 600 }}>{cat.name}</span>
                      <div className="text-xs text-muted">ID #{cat.id}</div>
                    </td>
                    <td style={{ maxWidth: 320 }}>{cat.description || '—'}</td>
                    <td>
                      <div className="flex">
                        <button
                          className={`${styles.switch} ${cat.enabled ? styles.switchOn : ''}`}
                          disabled={busyId === cat.id}
                          onClick={() => handleToggle(cat)}
                          aria-label={cat.enabled ? '停用' : '启用'}
                        />
                        <span
                          className="text-sm"
                          style={{ color: cat.enabled ? 'var(--ok)' : 'var(--ink-3)' }}
                        >
                          {cat.enabled ? '启用' : '停用'}
                        </span>
                      </div>
                    </td>
                    <td className="text-sm text-muted">
                      {formatDateTime(cat.updatedAt || cat.createdAt)}
                    </td>
                    <td>
                      <div className="table-actions">
                        <button
                          className="btn btn-outline btn-sm"
                          onClick={() => openEdit(cat)}
                        >
                          编辑
                        </button>
                        <button
                          className="btn btn-danger-outline btn-sm"
                          disabled={busyId === cat.id}
                          onClick={() => handleDelete(cat)}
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

      <Modal
        open={modalOpen}
        onClose={() => !saving && setModalOpen(false)}
        title={editing ? '编辑分类' : '新建分类'}
        width={460}
      >
        <form onSubmit={submit}>
          <div className="field">
            <label className="field-label">
              分类名称 <span className="req">*</span>
            </label>
            <input
              className="input"
              value={name}
              maxLength={32}
              onChange={(e) => setName(e.target.value)}
              placeholder="如：传统技艺"
              autoFocus
            />
            <div className="hint">
              <span>必填，最多 32 个字符</span>
              <span>{name.length} / 32</span>
            </div>
          </div>
          <div className="field">
            <label className="field-label">分类描述</label>
            <textarea
              className="textarea"
              value={description}
              maxLength={200}
              style={{ minHeight: 70 }}
              onChange={(e) => setDescription(e.target.value)}
              placeholder="可选，简单说明该分类涵盖的内容"
            />
            <div className="hint">
              <span />
              <span>{description.length} / 200</span>
            </div>
          </div>
          <div className="field">
            <label className="field-label">排序值（0–9999）</label>
            <input
              className="input"
              type="number"
              min={0}
              max={9999}
              value={sortOrder}
              onChange={(e) => setSortOrder(e.target.value)}
            />
            <div className="hint">
              <span>数值越小越靠前</span>
            </div>
          </div>
          {formError && <div className="alert alert-error">{formError}</div>}
          <div className="flex" style={{ justifyContent: 'flex-end', marginTop: 16 }}>
            <button
              type="button"
              className="btn btn-outline"
              onClick={() => setModalOpen(false)}
              disabled={saving}
            >
              取消
            </button>
            <button className="btn btn-primary" disabled={saving}>
              {saving ? '保存中…' : editing ? '保存修改' : '创建分类'}
            </button>
          </div>
        </form>
      </Modal>
    </div>
  );
}
