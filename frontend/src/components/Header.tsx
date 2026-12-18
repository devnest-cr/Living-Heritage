'use client';

import Link from 'next/link';
import { usePathname, useRouter } from 'next/navigation';
import { useEffect, useRef, useState } from 'react';
import { AUTH_EVENT, getCurrentUser, isAdminStaff, logout } from '@/lib/auth';
import { UserInfo } from '@/lib/types';
import styles from './Header.module.css';

const NAV = [
  { href: '/', label: '首页' },
  { href: '/items', label: '展品' },
  { href: '/inheritors', label: '传承人' },
  { href: '/exhibitions', label: '展览' },
  { href: '/reservations', label: '预约参观' },
];

export default function Header() {
  const pathname = usePathname() || '/';
  const router = useRouter();
  const [user, setUser] = useState<UserInfo | null>(null);
  const [ready, setReady] = useState(false);
  const [menuOpen, setMenuOpen] = useState(false);
  const [mobileOpen, setMobileOpen] = useState(false);
  const menuRef = useRef<HTMLDivElement>(null);

  useEffect(() => {
    const sync = () => {
      setUser(getCurrentUser());
      setReady(true);
    };
    sync();
    window.addEventListener(AUTH_EVENT, sync);
    window.addEventListener('storage', sync);
    return () => {
      window.removeEventListener(AUTH_EVENT, sync);
      window.removeEventListener('storage', sync);
    };
  }, []);

  useEffect(() => {
    queueMicrotask(() => {
      setMenuOpen(false);
      setMobileOpen(false);
    });
  }, [pathname]);

  useEffect(() => {
    const onClick = (e: MouseEvent) => {
      if (menuRef.current && !menuRef.current.contains(e.target as Node)) {
        setMenuOpen(false);
      }
    };
    document.addEventListener('mousedown', onClick);
    return () => document.removeEventListener('mousedown', onClick);
  }, []);

  const isActive = (href: string) => {
    if (href === '/') return pathname === '/';
    return pathname === href || pathname.startsWith(href + '/');
  };

  const handleLogout = () => {
    logout();
    setUser(null);
    setMenuOpen(false);
    router.push('/');
  };

  return (
    <header className={styles.header}>
      <div className={`container ${styles.inner}`}>
        <Link href="/" className={styles.logo}>
          <span className={styles.seal}>遗</span>
          <span className={styles.logoText}>
            <strong>非遗数字展馆</strong>
            <em>Heritage Museum</em>
          </span>
        </Link>

        <nav className={styles.nav} aria-label="主导航">
          {NAV.map((item) => (
            <Link
              key={item.href}
              href={item.href}
              className={`${styles.navLink} ${isActive(item.href) ? styles.active : ''}`}
            >
              {item.label}
            </Link>
          ))}
        </nav>

        <div className={styles.actions}>
          {!ready ? (
            <span className={styles.placeholder} />
          ) : user ? (
            <div className={styles.userMenu} ref={menuRef}>
              <button
                className={styles.userButton}
                onClick={() => setMenuOpen((v) => !v)}
                aria-expanded={menuOpen}
              >
                <span className={styles.avatar}>{Array.from(user.nickname || user.username)[0]}</span>
                <span className={styles.userName}>{user.nickname || user.username}</span>
                <span className={styles.caret}>▾</span>
              </button>
              {menuOpen && (
                <div className={styles.dropdown}>
                  <div className={styles.dropdownHead}>
                    <div className={styles.dropdownName}>{user.nickname || user.username}</div>
                    <div className={styles.dropdownMeta}>
                      @{user.username} · {user.roleLabel}
                    </div>
                  </div>
                  <Link href="/favorites" className={styles.dropdownItem}>
                    我的收藏
                  </Link>
                  <Link href="/profile" className={styles.dropdownItem}>
                    个人中心
                  </Link>
                  {isAdminStaff() && (
                    <Link href="/admin" className={styles.dropdownItem}>
                      管理后台
                    </Link>
                  )}
                  <button className={styles.dropdownItemDanger} onClick={handleLogout}>
                    退出登录
                  </button>
                </div>
              )}
            </div>
          ) : (
            <div className={styles.guestActions}>
              <Link href="/login" className={styles.loginLink}>
                登录
              </Link>
              <Link href="/register" className="btn btn-primary btn-sm">
                注册
              </Link>
            </div>
          )}

          <button
            className={styles.menuToggle}
            onClick={() => setMobileOpen((v) => !v)}
            aria-label="展开菜单"
          >
            <span />
            <span />
            <span />
          </button>
        </div>
      </div>

      {mobileOpen && (
        <div className={styles.mobilePanel}>
          {NAV.map((item) => (
            <Link
              key={item.href}
              href={item.href}
              className={`${styles.mobileLink} ${isActive(item.href) ? styles.mobileActive : ''}`}
            >
              {item.label}
            </Link>
          ))}
          <div className={styles.mobileDivider} />
          {user ? (
            <>
              <Link href="/favorites" className={styles.mobileLink}>
                我的收藏
              </Link>
              <Link href="/profile" className={styles.mobileLink}>
                个人中心
              </Link>
              {isAdminStaff() && (
                <Link href="/admin" className={styles.mobileLink}>
                  管理后台
                </Link>
              )}
              <button className={styles.mobileLogout} onClick={handleLogout}>
                退出登录
              </button>
            </>
          ) : (
            <div className={styles.mobileGuest}>
              <Link href="/login" className="btn btn-outline btn-block">
                登录
              </Link>
              <Link href="/register" className="btn btn-primary btn-block">
                注册
              </Link>
            </div>
          )}
        </div>
      )}
    </header>
  );
}
