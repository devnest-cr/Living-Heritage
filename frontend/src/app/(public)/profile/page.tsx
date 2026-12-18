'use client';

import Link from 'next/link';
import { usePathname, useRouter } from 'next/navigation';
import { useCallback, useEffect, useState } from 'react';
import { confirmDialog } from '@/components/Confirm';
import Pagination from '@/components/Pagination';
import { toast } from '@/components/Toast';
import {
  changePassword,
  getCurrentUser,
  isLoggedIn,
  logout,
} from '@/lib/auth';
import { MyCommentView, PageResult, UserInfo } from '@/lib/types';
import { formatDateTime } from '@/lib/utils';
import { deleteComment, getMyComments } from '@/services/personal';
import styles from '../user.module.css';

const PAGE_SIZE = 10;

export default function ProfilePage() {
  const router = useRouter();
  const pathname = usePathname() || '/profile';
  const [checked, setChecked] = useState(false);
  const [user, setUser] = useState<UserInfo | null>(null);

  // 修改密码
  const [oldPassword, setOldPassword] = useState('');
  const [newPassword, setNewPassword] = useState('');
  const [confirmPwd, setConfirmPwd] = useState('');
  const [pwdError, setPwdError] = useState('');
  const [pwdSaving, setPwdSaving] = useState(false);

  // 我的评论
  const [comments, setComments] = useState<PageResult<MyCommentView>>({
    records: [],
    total: 0,
    page: 1,
    size: PAGE_SIZE,
  });
  const [page, setPage] = useState(1);
  const [loading, setLoading] = useState(true);

  useEffect(() => {
    queueMicrotask(() => {
      if (!isLoggedIn()) {
        router.replace('/login?redirect=' + encodeURIComponent(pathname));
        return;
      }
      setUser(getCurrentUser());
      setChecked(true);
    });
  }, [router, pathname]);

  const loadComments = useCallback(async () => {
    setLoading(true);
    try {
      const res = await getMyComments({ page, size: PAGE_SIZE });
      setComments(res);
    } catch (err) {
      toast.error(err instanceof Error ? err.message : '评论加载失败');
    } finally {
      setLoading(false);
    }
  }, [page]);

  useEffect(() => {
    queueMicrotask(() => {
      if (checked) void loadComments();
    });
  }, [checked, loadComments]);

  const submitPassword = async (e: React.FormEvent) => {
    e.preventDefault();
    setPwdError('');
    if (!oldPassword || !newPassword) {
      setPwdError('请填写原密码和新密码');
      return;
    }
    if (!/^[\x21-\x7E]{8,64}$/.test(newPassword) || !/[A-Za-z]/.test(newPassword) || !/\d/.test(newPassword)) {
      setPwdError('新密码需为 8–64 位可见字符，并同时包含字母和数字');
      return;
    }
    if (newPassword !== confirmPwd) {
      setPwdError('两次输入的新密码不一致');
      return;
    }
    setPwdSaving(true);
    try {
      await changePassword({ oldPassword, newPassword });
      setUser(getCurrentUser());
      setOldPassword('');
      setNewPassword('');
      setConfirmPwd('');
      toast.success('密码修改成功，已自动更新登录凭证');
    } catch (err) {
      setPwdError(err instanceof Error ? err.message : '修改失败');
    } finally {
      setPwdSaving(false);
    }
  };

  const handleDeleteComment = async (id: number) => {
    if (!(await confirmDialog({ title: '删除评论', message: '确定删除这条评论吗？', confirmText: '删除', danger: true }))) return;
    try {
      await deleteComment(id);
      toast.success('评论已删除');
      if (comments.records.length === 1 && page > 1) {
        setPage(page - 1);
      } else {
        loadComments();
      }
    } catch (err) {
      toast.error(err instanceof Error ? err.message : '删除失败');
    }
  };

  if (!checked || !user) {
    return (
      <div className={`container ${styles.guardLoading}`}>
        <div className="loading-block">
          <span className="spinner" />
          正在校验登录状态…
        </div>
      </div>
    );
  }

  return (
    <div className="page">
      <div className="container">
        <div className="page-head">
          <div>
            <h1 className="page-title">个人中心</h1>
            <p className="page-desc">管理账号信息、修改密码，查看并管理我的评论</p>
          </div>
          <div className="page-actions">
            <Link href="/favorites" className="btn btn-outline btn-sm">
              我的收藏
            </Link>
            <Link href="/reservations" className="btn btn-outline btn-sm">
              我的预约
            </Link>
          </div>
        </div>

        <div className={styles.profileGrid}>
          <aside className={styles.profileSide}>
            <div className={styles.profileCard}>
              <div className={styles.profileAvatar}>
                {Array.from(user.nickname || user.username)[0]}
              </div>
              <div className={styles.profileName}>{user.nickname || user.username}</div>
              <div className={styles.profileAccount}>@{user.username}</div>
              <div className="mt-12">
                <span
                  className={`badge badge-${user.role.toLowerCase()}`}
                >
                  {user.roleLabel}
                </span>
              </div>
              <div className="divider" />
              <button
                className="btn btn-danger-outline btn-block btn-sm"
                onClick={() => logout()}
              >
                退出登录
              </button>
            </div>
          </aside>

          <div>
            <div className={styles.profileCard} style={{ marginBottom: 18 }}>
              <h2 className="card-title">修改密码</h2>
              <form onSubmit={submitPassword} style={{ maxWidth: 420 }}>
                <div className="field">
                  <label className="field-label">原密码</label>
                  <input
                    className="input"
                    type="password"
                    autoComplete="current-password"
                    value={oldPassword}
                    onChange={(e) => setOldPassword(e.target.value)}
                  />
                </div>
                <div className="field">
                  <label className="field-label">新密码</label>
                  <input
                    className="input"
                    type="password"
                    autoComplete="new-password"
                    placeholder="8–64 位，需同时包含字母和数字"
                    value={newPassword}
                    onChange={(e) => setNewPassword(e.target.value)}
                  />
                </div>
                <div className="field">
                  <label className="field-label">确认新密码</label>
                  <input
                    className="input"
                    type="password"
                    autoComplete="new-password"
                    value={confirmPwd}
                    onChange={(e) => setConfirmPwd(e.target.value)}
                  />
                </div>
                {pwdError && (
                  <div className="alert alert-error mb-12">{pwdError}</div>
                )}
                <button className="btn btn-primary" disabled={pwdSaving}>
                  {pwdSaving ? '提交中…' : '确认修改'}
                </button>
                <div className="hint">
                  <span>修改成功后旧登录凭证立即失效，当前页面会自动换用新凭证。</span>
                </div>
              </form>
            </div>

            <div className={styles.profileCard}>
              <div className="flex-between mb-12">
                <h2 className="card-title" style={{ marginBottom: 0 }}>
                  我的评论
                </h2>
                <span className="text-sm text-muted">共 {comments.total} 条</span>
              </div>

              {loading ? (
                <div className="loading-block">
                  <span className="spinner" />
                  评论加载中…
                </div>
              ) : comments.records.length === 0 ? (
                <div className={styles.empty} style={{ textAlign: 'center', padding: '30px 0', color: 'var(--ink-3)' }}>
                  还没有发表过评论
                </div>
              ) : (
                <div>
                  {comments.records.map((c) => {
                    const url =
                      c.type === 'ITEM'
                        ? `/items/${c.targetId}`
                        : c.type === 'INHERITOR'
                          ? `/inheritors/${c.targetId}`
                          : `/exhibitions/${c.targetId}`;
                    return (
                      <div key={c.id} className={styles.commentAdminItem}>
                        <div className="flex flex-wrap" style={{ gap: 8 }}>
                          <span className="badge badge-gold">{c.typeLabel}</span>
                          {c.status === 'HIDDEN' ? (
                            <span className="badge badge-hidden">{c.statusLabel}</span>
                          ) : (
                            <span className="badge badge-visible">{c.statusLabel}</span>
                          )}
                          <Link href={url} style={{ fontWeight: 600, color: 'var(--ink)' }}>
                            {c.targetName}
                          </Link>
                          <span className="text-xs text-muted" style={{ marginLeft: 'auto' }}>
                            {formatDateTime(c.createdAt)}
                          </span>
                        </div>
                        <p className="pre-wrap mt-8" style={{ fontSize: 14, color: 'var(--ink-2)' }}>
                          {c.content}
                        </p>
                        {c.status === 'HIDDEN' && c.hiddenReason && (
                          <div className="alert alert-warn mt-8">
                            隐藏原因：{c.hiddenReason}
                          </div>
                        )}
                        <div className="mt-8" style={{ display: 'flex', gap: 10 }}>
                          <button
                            className="btn btn-danger-outline btn-sm"
                            onClick={() => handleDeleteComment(c.id)}
                          >
                            删除
                          </button>
                          <Link href={url} className="btn btn-outline btn-sm">
                            查看原文
                          </Link>
                        </div>
                      </div>
                    );
                  })}
                  <Pagination
                    page={page}
                    size={PAGE_SIZE}
                    total={comments.total}
                    onChange={setPage}
                  />
                </div>
              )}
            </div>
          </div>
        </div>
      </div>
    </div>
  );
}
