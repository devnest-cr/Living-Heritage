'use client';

import Link from 'next/link';
import { useEffect, useState } from 'react';
import { getCurrentUser, isLoggedIn, login } from '@/lib/auth';
import { UserInfo } from '@/lib/types';
import styles from '../auth.module.css';

export default function LoginPage() {
  const [username, setUsername] = useState('');
  const [password, setPassword] = useState('');
  const [showPwd, setShowPwd] = useState(false);
  const [error, setError] = useState('');
  const [loading, setLoading] = useState(false);
  const [redirect, setRedirect] = useState('/');
  const [existing, setExisting] = useState<UserInfo | null>(null);

  useEffect(() => {
    queueMicrotask(() => {
      const sp = new URLSearchParams(window.location.search);
      const r = sp.get('redirect') || '/';
      // 只允许站内相对路径，避免开放重定向
      setRedirect(r.startsWith('/') && !r.startsWith('//') ? r : '/');
      if (isLoggedIn()) setExisting(getCurrentUser());
    });
  }, []);

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!username.trim() || !password) {
      setError('请输入用户名和密码');
      return;
    }
    setLoading(true);
    setError('');
    try {
      await login({ username: username.trim(), password });
      window.location.href = redirect;
    } catch (err) {
      setError(err instanceof Error ? err.message : '登录失败');
      setLoading(false);
    }
  };

  const registerHref =
    redirect === '/' ? '/register' : `/register?redirect=${encodeURIComponent(redirect)}`;

  return (
    <div className={styles.authWrap}>
      <div className={styles.authCard}>
        <div className={styles.authBrand}>
          <span className={styles.authSeal}>遗</span>
          <div>
            <h1 className={styles.authTitle}>欢迎回来</h1>
            <div className={styles.authSub}>登录非遗数字展馆，收藏、评论与预约参观</div>
          </div>
        </div>

        {existing && (
          <div className={styles.loggedBanner}>
            <span>
              当前已登录：{existing.nickname || existing.username}（{existing.roleLabel}）
            </span>
            {existing.role !== 'USER' ? (
              <Link href="/admin">进入后台 →</Link>
            ) : (
              <Link href={redirect}>继续浏览 →</Link>
            )}
          </div>
        )}

        <form className={styles.authForm} onSubmit={handleSubmit}>
          <div className="field">
            <label className="field-label" htmlFor="login-username">
              用户名
            </label>
            <input
              id="login-username"
              className="input"
              placeholder="请输入用户名"
              autoComplete="username"
              value={username}
              onChange={(e) => setUsername(e.target.value)}
              autoFocus
            />
          </div>

          <div className="field">
            <label className="field-label" htmlFor="login-password">
              密码
            </label>
            <div className={styles.passwordWrap}>
              <input
                id="login-password"
                className="input"
                type={showPwd ? 'text' : 'password'}
                placeholder="请输入密码"
                autoComplete="current-password"
                value={password}
                onChange={(e) => setPassword(e.target.value)}
              />
              <button
                type="button"
                className={styles.eyeBtn}
                onClick={() => setShowPwd((v) => !v)}
              >
                {showPwd ? '隐藏' : '显示'}
              </button>
            </div>
          </div>

          {error && <div className="alert alert-error">{error}</div>}

          <button
            type="submit"
            className={`btn btn-primary btn-block btn-lg ${styles.submitBtn}`}
            disabled={loading}
          >
            {loading ? '登录中…' : '登录'}
          </button>
        </form>

        <div className={styles.authFoot}>
          还没有账号？<Link href={registerHref}>立即注册</Link>
        </div>

        <div className={styles.authTips}>
          提示：普通注册用户可收藏、评论和预约参观；内容编辑、审核员与管理员账号由管理员在后台创建。
        </div>
      </div>
    </div>
  );
}
