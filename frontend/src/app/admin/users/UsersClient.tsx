'use client';

import { useCallback, useEffect, useState } from 'react';
import { confirmDialog } from '@/components/Confirm';
import Modal from '@/components/Modal';
import Pagination from '@/components/Pagination';
import { toast } from '@/components/Toast';
import { getCurrentUser } from '@/lib/auth';
import { AdminUserView, PageResult, Role } from '@/lib/types';
import {
  ROLE_LABELS,
  ROLE_OPTIONS,
  formatDateTime,
} from '@/lib/utils';
import {
  createUser,
  getAdminUsers,
  resetUserPassword,
  updateUserRole,
  updateUserStatus,
} from '@/services/admin';
import styles from '../admin.module.css';

const PAGE_SIZE = 10;

export default function AdminUsersPage() {
  const [keywordDraft, setKeywordDraft] = useState('');
  const [filters, setFilters] = useState<{ keyword: string; role: Role | ''; enabled: string }>({
    keyword: '',
    role: '',
    enabled: '',
  });
  const [page, setPage] = useState(1);
  const [data, setData] = useState<PageResult<AdminUserView>>({
    records: [],
    total: 0,
    page: 1,
    size: PAGE_SIZE,
  });
  const [loading, setLoading] = useState(true);
  const [busyId, setBusyId] = useState<number | null>(null);
  const [me, setMe] = useState<number | null>(null);

  // 新建用户
  const [createOpen, setCreateOpen] = useState(false);
  const [cUsername, setCUsername] = useState('');
  const [cNickname, setCNickname] = useState('');
  const [cPassword, setCPassword] = useState('');
  const [cRole, setCRole] = useState<Role>('USER');
  const [cError, setCError] = useState('');
  const [cBusy, setCBusy] = useState(false);

  // 重置密码
  const [pwdTarget, setPwdTarget] = useState<AdminUserView | null>(null);
  const [newPwd, setNewPwd] = useState('');
  const [pwdError, setPwdError] = useState('');
  const [pwdBusy, setPwdBusy] = useState(false);

  useEffect(() => {
    queueMicrotask(() => {
      const user = getCurrentUser();
      if (user) setMe(user.id);
    });
  }, []);

  const load = useCallback(async () => {
    setLoading(true);
    try {
      const res = await getAdminUsers({
        keyword: filters.keyword || undefined,
        role: filters.role || undefined,
        enabled: filters.enabled === '' ? undefined : filters.enabled === 'true',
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

  const handleRoleChange = async (user: AdminUserView, role: Role) => {
    if (role === user.role) return;
    const ok = await confirmDialog({
      title: '修改用户角色',
      message: `确定将「${user.nickname || user.username}」的角色由「${user.roleLabel}」改为「${ROLE_LABELS[role]}」吗？修改后该用户现有登录会立即失效。`,
      confirmText: '确认修改',
      danger: true,
    });
    if (!ok) return;
    setBusyId(user.id);
    try {
      await updateUserRole(user.id, role);
      toast.success('角色已更新，该用户需重新登录');
      load();
    } catch (err) {
      toast.error(err instanceof Error ? err.message : '修改失败');
    } finally {
      setBusyId(null);
    }
  };

  const handleStatusToggle = async (user: AdminUserView) => {
    const next = !user.enabled;
    const msg = next
      ? `确定启用账号「${user.username}」吗？`
      : `确定禁用账号「${user.username}」吗？禁用后该用户将无法登录，现有登录会立即失效。`;
    const ok = await confirmDialog({
      title: next ? '启用账号' : '禁用账号',
      message: msg,
      confirmText: next ? '启用' : '禁用',
      danger: next,
    });
    if (!ok) return;
    setBusyId(user.id);
    try {
      await updateUserStatus(user.id, next);
      toast.success(next ? '账号已启用' : '账号已禁用');
      load();
    } catch (err) {
      toast.error(err instanceof Error ? err.message : '操作失败');
    } finally {
      setBusyId(null);
    }
  };

  const submitCreate = async (e: React.FormEvent) => {
    e.preventDefault();
    setCError('');
    const username = cUsername.trim();
    if (!/^[A-Za-z0-9_]{4,32}$/.test(username)) {
      setCError('用户名需为 4–32 位字母、数字或下划线');
      return;
    }
    if (cNickname.trim().length > 32) {
      setCError('昵称最多 32 个字符');
      return;
    }
    if (
      !/^[\x21-\x7E]{8,64}$/.test(cPassword) ||
      !/[A-Za-z]/.test(cPassword) ||
      !/\d/.test(cPassword)
    ) {
      setCError('密码需为 8–64 位可见字符，并同时包含字母和数字');
      return;
    }
    setCBusy(true);
    try {
      await createUser({
        username,
        password: cPassword,
        nickname: cNickname.trim() || undefined,
        role: cRole,
      });
      toast.success('用户创建成功');
      setCreateOpen(false);
      setCUsername('');
      setCNickname('');
      setCPassword('');
      setCRole('USER');
      if (page !== 1) setPage(1);
      else load();
    } catch (err) {
      setCError(err instanceof Error ? err.message : '创建失败');
    } finally {
      setCBusy(false);
    }
  };

  const submitResetPwd = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!pwdTarget) return;
    setPwdError('');
    if (
      !/^[\x21-\x7E]{8,64}$/.test(newPwd) ||
      !/[A-Za-z]/.test(newPwd) ||
      !/\d/.test(newPwd)
    ) {
      setPwdError('新密码需为 8–64 位可见字符，并同时包含字母和数字');
      return;
    }
    setPwdBusy(true);
    try {
      await resetUserPassword(pwdTarget.id, newPwd);
      toast.success(`已重置「${pwdTarget.username}」的密码，请通知用户使用新密码登录`);
      setPwdTarget(null);
      setNewPwd('');
    } catch (err) {
      setPwdError(err instanceof Error ? err.message : '重置失败');
    } finally {
      setPwdBusy(false);
    }
  };

  return (
    <div>
      <div className={styles.head}>
        <div>
          <h1 className={styles.title}>用户管理</h1>
          <div className={styles.subtitle}>
            管理注册用户与后台账号：新建账号、调整角色、启用/禁用、重置密码
          </div>
        </div>
        <div className={styles.actions}>
          <button
            className="btn btn-primary btn-sm"
            onClick={() => {
              setCError('');
              setCreateOpen(true);
            }}
          >
            ＋ 新建用户
          </button>
        </div>
      </div>

      <div className={styles.filters}>
        <input
          className={`input ${styles.search}`}
          placeholder="搜索用户名或昵称…"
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
          value={filters.role}
          onChange={(e) => apply({ role: e.target.value as Role | '' })}
        >
          <option value="">全部角色</option>
          {ROLE_OPTIONS.map((r) => (
            <option key={r} value={r}>
              {ROLE_LABELS[r]}
            </option>
          ))}
        </select>
        <select
          className="select"
          value={filters.enabled}
          onChange={(e) => apply({ enabled: e.target.value })}
        >
          <option value="">全部状态</option>
          <option value="true">已启用</option>
          <option value="false">已禁用</option>
        </select>
        {(filters.keyword || filters.role || filters.enabled) && (
          <button
            className="btn btn-ghost btn-sm"
            onClick={() => {
              setKeywordDraft('');
              setFilters({ keyword: '', role: '', enabled: '' });
              setPage(1);
            }}
          >
            重置
          </button>
        )}
        <span className={styles.spacer} />
        <span className="text-sm text-muted">共 {data.total} 个用户</span>
      </div>

      {loading ? (
        <div className="loading-block">
          <span className="spinner" />
          用户加载中…
        </div>
      ) : data.records.length === 0 ? (
        <div className="empty">
          <div className="empty-icon">☺</div>
          <div className="empty-title">没有符合条件的用户</div>
        </div>
      ) : (
        <div className="table-wrap">
          <table className="data-table">
            <thead>
              <tr>
                <th>ID</th>
                <th>用户名 / 昵称</th>
                <th>角色</th>
                <th>状态</th>
                <th>创建时间</th>
                <th>操作</th>
              </tr>
            </thead>
            <tbody>
              {data.records.map((u) => (
                <tr key={u.id}>
                  <td className="text-muted">#{u.id}</td>
                  <td>
                    <div style={{ fontWeight: 600 }}>
                      {u.username}
                      {u.id === me && (
                        <span className="badge badge-gold" style={{ marginLeft: 6 }}>
                          我
                        </span>
                      )}
                    </div>
                    <div className="text-xs text-muted">{u.nickname || '未设置昵称'}</div>
                  </td>
                  <td>
                    <select
                      className={styles.inlineSelect}
                      value={u.role}
                      disabled={busyId === u.id || u.id === me}
                      title={u.id === me ? '不能修改自己的角色' : '修改角色'}
                      onChange={(e) => handleRoleChange(u, e.target.value as Role)}
                    >
                      {ROLE_OPTIONS.map((r) => (
                        <option key={r} value={r}>
                          {ROLE_LABELS[r]}
                        </option>
                      ))}
                    </select>
                  </td>
                  <td>
                    <div className="flex">
                      <button
                        className={`${styles.switch} ${u.enabled ? styles.switchOn : ''}`}
                        disabled={busyId === u.id || u.id === me}
                        title={u.id === me ? '不能禁用自己' : u.enabled ? '点击禁用' : '点击启用'}
                        onClick={() => handleStatusToggle(u)}
                        aria-label={u.enabled ? '禁用' : '启用'}
                      />
                      <span className="text-sm" style={{ color: u.enabled ? 'var(--ok)' : 'var(--err)' }}>
                        {u.enabled ? '启用' : '禁用'}
                      </span>
                    </div>
                  </td>
                  <td className="text-sm text-muted">{formatDateTime(u.createdAt)}</td>
                  <td>
                    <div className="table-actions">
                      <button
                        className="btn btn-outline btn-sm"
                        onClick={() => {
                          setPwdTarget(u);
                          setNewPwd('');
                          setPwdError('');
                        }}
                      >
                        重置密码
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

      {/* 新建用户 */}
      <Modal
        open={createOpen}
        onClose={() => !cBusy && setCreateOpen(false)}
        title="新建用户"
        width={480}
      >
        <form onSubmit={submitCreate}>
          <div className="field">
            <label className="field-label">
              用户名 <span className="req">*</span>
            </label>
            <input
              className="input"
              value={cUsername}
              onChange={(e) => setCUsername(e.target.value)}
              placeholder="4–32 位字母、数字或下划线"
              autoFocus
            />
          </div>
          <div className="field">
            <label className="field-label">昵称</label>
            <input
              className="input"
              value={cNickname}
              maxLength={32}
              onChange={(e) => setCNickname(e.target.value)}
              placeholder="可选，最多 32 个字符"
            />
          </div>
          <div className="form-row">
            <div className="field">
              <label className="field-label">
                初始密码 <span className="req">*</span>
              </label>
              <input
                className="input"
                type="text"
                value={cPassword}
                onChange={(e) => setCPassword(e.target.value)}
                placeholder="8–64 位，含字母和数字"
              />
            </div>
            <div className="field">
              <label className="field-label">
                角色 <span className="req">*</span>
              </label>
              <select
                className="select"
                value={cRole}
                onChange={(e) => setCRole(e.target.value as Role)}
              >
                {ROLE_OPTIONS.map((r) => (
                  <option key={r} value={r}>
                    {ROLE_LABELS[r]}
                  </option>
                ))}
              </select>
            </div>
          </div>
          {cError && <div className="alert alert-error">{cError}</div>}
          <div className="flex" style={{ justifyContent: 'flex-end', marginTop: 16 }}>
            <button
              type="button"
              className="btn btn-outline"
              onClick={() => setCreateOpen(false)}
              disabled={cBusy}
            >
              取消
            </button>
            <button className="btn btn-primary" disabled={cBusy}>
              {cBusy ? '创建中…' : '创建用户'}
            </button>
          </div>
        </form>
      </Modal>

      {/* 重置密码 */}
      <Modal
        open={!!pwdTarget}
        onClose={() => !pwdBusy && setPwdTarget(null)}
        title={`重置密码 · ${pwdTarget?.username || ''}`}
        width={440}
      >
        <form onSubmit={submitResetPwd}>
          <p className="text-sm text-muted mb-12">
            重置后该用户现有登录会立即失效，需使用新密码重新登录。
          </p>
          <div className="field">
            <label className="field-label">
              新密码 <span className="req">*</span>
            </label>
            <input
              className="input"
              type="text"
              value={newPwd}
              onChange={(e) => setNewPwd(e.target.value)}
              placeholder="8–64 位可见字符，含字母和数字"
              autoFocus
            />
          </div>
          {pwdError && <div className="alert alert-error">{pwdError}</div>}
          <div className="flex" style={{ justifyContent: 'flex-end', marginTop: 16 }}>
            <button
              type="button"
              className="btn btn-outline"
              onClick={() => setPwdTarget(null)}
              disabled={pwdBusy}
            >
              取消
            </button>
            <button className="btn btn-primary" disabled={pwdBusy}>
              {pwdBusy ? '重置中…' : '确认重置'}
            </button>
          </div>
        </form>
      </Modal>
    </div>
  );
}
