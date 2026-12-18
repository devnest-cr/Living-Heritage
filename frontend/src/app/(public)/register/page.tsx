'use client';

import Link from 'next/link';
import { useEffect, useState } from 'react';
import { register } from '@/lib/auth';
import styles from '../auth.module.css';

export default function RegisterPage() {
  const [username, setUsername] = useState('');
  const [nickname, setNickname] = useState('');
  const [password, setPassword] = useState('');
  const [confirm, setConfirm] = useState('');
  const [showPwd, setShowPwd] = useState(false);
  const [error, setError] = useState('');
  const [loading, setLoading] = useState(false);
  const [redirect, setRedirect] = useState('/');

  useEffect(() => {
    queueMicrotask(() => {
      const sp = new URLSearchParams(window.location.search);
      const r = sp.get('redirect') || '/';
      setRedirect(r.startsWith('/') && !r.startsWith('//') ? r : '/');
    });
  }, []);

  const validate = (): string => {
    if (!/^[A-Za-z0-9_]{4,32}$/.test(username.trim())) {
      return '用户名需为 4–32 位字母、数字或下划线';
    }
    if (nickname.trim().length > 32) {
      return '昵称最多 32 个字符';
    }
    if (!/^[\x21-\x7E]{8,64}$/.test(password)) {
      return '密码需为 8–64 位可见 ASCII 字符（不能含空格或中文）';
    }
    if (!/[A-Za-z]/.test(password) || !/\d/.test(password)) {
      return '密码需同时包含字母和数字';
    }
    if (password !== confirm) {
      return '两次输入的密码不一致';
    }
    return '';
  };

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    const msg = validate();
    if (msg) {
      setError(msg);
      return;
    }
    setLoading(true);
    setError('');
    try {
      await register({
        username: username.trim(),
        password,
        nickname: nickname.trim() || undefined,
      });
      window.location.href = redirect;
    } catch (err) {
      setError(err instanceof Error ? err.message : '注册失败');
      setLoading(false);
    }
  };

  const loginHref =
    redirect === '/' ? '/login' : `/login?redirect=${encodeURIComponent(redirect)}`;

  return (
    <div className={styles.authWrap}>
      <div className={styles.authCard}>
        <div className={styles.authBrand}>
          <span className={styles.authSeal}>遗</span>
          <div>
            <h1 className={styles.authTitle}>注册账号</h1>
            <div className={styles.authSub}>加入非遗数字展馆，开启你的文化之旅</div>
          </div>
        </div>

        <form className={styles.authForm} onSubmit={handleSubmit}>
          <div className="field">
            <label className="field-label" htmlFor="reg-username">
              用户名 <span className="req">*</span>
            </label>
            <input
              id="reg-username"
              className="input"
              placeholder="4–32 位字母、数字或下划线"
              autoComplete="username"
              value={username}
              onChange={(e) => setUsername(e.target.value)}
              autoFocus
            />
          </div>

          <div className="field">
            <label className="field-label" htmlFor="reg-nickname">
              昵称
            </label>
            <input
              id="reg-nickname"
              className="input"
              placeholder="可选，展示在评论中，最多 32 个字符"
              maxLength={32}
              value={nickname}
              onChange={(e) => setNickname(e.target.value)}
            />
          </div>

          <div className="field">
            <label className="field-label" htmlFor="reg-password">
              密码 <span className="req">*</span>
            </label>
            <div className={styles.passwordWrap}>
              <input
                id="reg-password"
                className="input"
                type={showPwd ? 'text' : 'password'}
                placeholder="8–64 位，需同时包含字母和数字"
                autoComplete="new-password"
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

          <div className="field">
            <label className="field-label" htmlFor="reg-confirm">
              确认密码 <span className="req">*</span>
            </label>
            <input
              id="reg-confirm"
              className="input"
              type={showPwd ? 'text' : 'password'}
              placeholder="请再次输入密码"
              autoComplete="new-password"
              value={confirm}
              onChange={(e) => setConfirm(e.target.value)}
            />
          </div>

          {error && <div className="alert alert-error">{error}</div>}

          <button
            type="submit"
            className={`btn btn-primary btn-block btn-lg ${styles.submitBtn}`}
            disabled={loading}
          >
            {loading ? '注册中…' : '注册并登录'}
          </button>
        </form>

        <div className={styles.authFoot}>
          已有账号？<Link href={loginHref}>前往登录</Link>
        </div>
      </div>
    </div>
  );
}
