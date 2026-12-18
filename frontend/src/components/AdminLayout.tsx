'use client';

import Link from 'next/link';
import { usePathname, useRouter } from 'next/navigation';
import { useEffect, useState } from 'react';
import {
  AUTH_EVENT,
  getCurrentUser,
  isLoggedIn,
  logout,
} from '@/lib/auth';
import { Role, UserInfo } from '@/lib/types';
import styles from './AdminLayout.module.css';

interface NavItem {
  href: string;
  label: string;
  icon: string;
  roles: Role[];
}

interface NavGroup {
  title: string;
  items: NavItem[];
}

const NAV_GROUPS: NavGroup[] = [
  {
    title: '工作台',
    items: [{ href: '/admin', label: '数据概览', icon: '◫', roles: ['EDITOR', 'AUDITOR', 'ADMIN'] }],
  },
  {
    title: '内容管理',
    items: [
      { href: '/admin/items', label: '展品管理', icon: '◈', roles: ['EDITOR', 'AUDITOR', 'ADMIN'] },
      {
        href: '/admin/inheritors',
        label: '传承人管理',
        icon: '◉',
        roles: ['EDITOR', 'AUDITOR', 'ADMIN'],
      },
      {
        href: '/admin/exhibitions',
        label: '展览管理',
        icon: '▤',
        roles: ['EDITOR', 'AUDITOR', 'ADMIN'],
      },
      { href: '/admin/media', label: '媒体库', icon: '▣', roles: ['EDITOR', 'ADMIN'] },
    ],
  },
  {
    title: '审核管理',
    items: [
      { href: '/admin/audits', label: '审核台', icon: '✓', roles: ['AUDITOR', 'ADMIN'] },
      { href: '/admin/comments', label: '评论管理', icon: '✎', roles: ['AUDITOR', 'ADMIN'] },
    ],
  },
  {
    title: '系统管理',
    items: [
      { href: '/admin/users', label: '用户管理', icon: '☺', roles: ['ADMIN'] },
      { href: '/admin/categories', label: '分类字典', icon: '☰', roles: ['ADMIN'] },
      { href: '/admin/slots', label: '预约时段', icon: '◷', roles: ['ADMIN'] },
      { href: '/admin/reservations', label: '预约核销', icon: '✓', roles: ['ADMIN'] },
      { href: '/admin/stats', label: '数据统计', icon: '◔', roles: ['ADMIN'] },
    ],
  },
];

const ALL_ITEMS = NAV_GROUPS.flatMap((g) => g.items);

function checkAccess(pathname: string, role: Role): boolean {
  // 精确匹配最长前缀
  const matched = ALL_ITEMS.filter(
    (item) => pathname === item.href || pathname.startsWith(item.href + '/')
  ).sort((a, b) => b.href.length - a.href.length)[0];
  if (!matched) return true;
  return matched.roles.includes(role);
}

export default function AdminLayout({ children }: { children: React.ReactNode }) {
  const pathname = usePathname() || '/admin';
  const router = useRouter();
  const [user, setUser] = useState<UserInfo | null>(null);
  const [checked, setChecked] = useState(false);
  const [sidebarOpen, setSidebarOpen] = useState(false);

  useEffect(() => {
    queueMicrotask(() => {
      if (!isLoggedIn()) {
        router.replace('/login?redirect=' + encodeURIComponent(pathname));
        return;
      }
      setUser(getCurrentUser());
      setChecked(true);
    });
    const sync = () => setUser(getCurrentUser());
    window.addEventListener(AUTH_EVENT, sync);
    return () => window.removeEventListener(AUTH_EVENT, sync);
    // 仅在首次进入时校验登录态，后续由事件同步
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, []);

  useEffect(() => {
    queueMicrotask(() => {
      setSidebarOpen(false);
    });
  }, [pathname]);

  if (!checked || !user) {
    return (
      <div className="loading-block" style={{ minHeight: '100vh' }}>
        <span className="spinner" />
        正在校验登录状态…
      </div>
    );
  }

  if (user.role === 'USER') {
    return (
      <div className={styles.forbidden}>
        <div className={styles.forbiddenCard}>
          <div className={styles.forbiddenIcon}>403</div>
          <h2>无权访问管理后台</h2>
          <p>当前账号为「{user.roleLabel}」，仅内容编辑、审核员与管理员可进入后台。</p>
          <Link href="/" className="btn btn-primary">
            返回前台
          </Link>
        </div>
      </div>
    );
  }

  const allowed = checkAccess(pathname, user.role);
  const activeGroup =
    NAV_GROUPS.find((g) => g.items.some((i) => i.href === pathname))?.title || '';
  const currentItem = ALL_ITEMS.filter(
    (i) => pathname === i.href || pathname.startsWith(i.href + '/')
  ).sort((a, b) => b.href.length - a.href.length)[0];

  const handleLogout = () => {
    logout();
  };

  return (
    <div className={styles.shell}>
      {sidebarOpen && <div className={styles.overlay} onClick={() => setSidebarOpen(false)} />}
      <aside className={`${styles.sidebar} ${sidebarOpen ? styles.sidebarOpen : ''}`}>
        <Link href="/admin" className={styles.brand}>
          <span className={styles.seal}>遗</span>
          <span className={styles.brandText}>
            <strong>非遗数字展馆</strong>
            <em>管理后台</em>
          </span>
        </Link>

        <div className={styles.userCard}>
          <span className={styles.avatar}>{Array.from(user.nickname || user.username)[0]}</span>
          <div className={styles.userInfo}>
            <div className={styles.userName}>{user.nickname || user.username}</div>
            <div className={styles.userRole}>{user.roleLabel}</div>
          </div>
        </div>

        <nav className={styles.nav}>
          {NAV_GROUPS.map((group) => {
            const visible = group.items.filter((item) => item.roles.includes(user.role));
            if (visible.length === 0) return null;
            return (
              <div key={group.title} className={styles.navGroup}>
                <div className={styles.navGroupTitle}>{group.title}</div>
                {visible.map((item) => {
                  const active =
                    item.href === '/admin'
                      ? pathname === '/admin'
                      : pathname === item.href || pathname.startsWith(item.href + '/');
                  return (
                    <Link
                      key={item.href}
                      href={item.href}
                      className={`${styles.navItem} ${active ? styles.navActive : ''}`}
                    >
                      <span className={styles.navIcon}>{item.icon}</span>
                      {item.label}
                    </Link>
                  );
                })}
              </div>
            );
          })}
        </nav>

        <div className={styles.sidebarFoot}>
          <Link href="/" className={styles.footLink}>
            ← 返回前台
          </Link>
          <button className={styles.logoutBtn} onClick={handleLogout}>
            退出登录
          </button>
        </div>
      </aside>

      <div className={styles.main}>
        <header className={styles.topbar}>
          <div className={styles.topLeft}>
            <button className={styles.toggle} onClick={() => setSidebarOpen(true)} aria-label="菜单">
              ☰
            </button>
            <div className={styles.crumb}>
              {activeGroup && <span className={styles.crumbGroup}>{activeGroup}</span>}
              <span className={styles.crumbCurrent}>{currentItem?.label || '管理后台'}</span>
            </div>
          </div>
          <div className={styles.topRight}>
            <Link href="/" className={styles.topLink}>
              前台首页
            </Link>
            <span className={styles.topUser}>{user.nickname || user.username}</span>
          </div>
        </header>
        <div className={styles.content}>
          {allowed ? (
            children
          ) : (
            <div className={styles.forbiddenCard} style={{ margin: '60px auto' }}>
              <div className={styles.forbiddenIcon}>403</div>
              <h2>当前角色无权访问该页面</h2>
              <p>
                您的角色为「{user.roleLabel}」，请从左侧菜单进入有权限的模块。
              </p>
              <Link href="/admin" className="btn btn-primary">
                返回工作台
              </Link>
            </div>
          )}
        </div>
      </div>
    </div>
  );
}
