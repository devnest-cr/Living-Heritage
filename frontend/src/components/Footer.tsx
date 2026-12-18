'use client';

import Link from 'next/link';
import styles from './Footer.module.css';

export default function Footer() {
  return (
    <footer className={styles.footer}>
      <div className={`container ${styles.inner}`}>
        <div className={styles.brand}>
          <span className={styles.seal}>遗</span>
          <div>
            <div className={styles.name}>非遗数字展馆</div>
            <div className={styles.slogan}>传承非物质文化遗产，让传统文化焕发新生</div>
          </div>
        </div>
        <div className={styles.links}>
          <Link href="/items">展品</Link>
          <Link href="/inheritors">传承人</Link>
          <Link href="/exhibitions">展览</Link>
          <Link href="/reservations">预约参观</Link>
        </div>
        <div className={styles.copy}>© 2026 非遗数字展馆 · 专业实训作品</div>
      </div>
    </footer>
  );
}
