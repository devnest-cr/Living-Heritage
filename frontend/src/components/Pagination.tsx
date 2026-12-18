'use client';

import { pageNumbers } from '@/lib/utils';
import styles from './Pagination.module.css';

interface PaginationProps {
  page: number;
  size: number;
  total: number;
  onChange: (page: number) => void;
}

export default function Pagination({ page, size, total, onChange }: PaginationProps) {
  if (total <= 0) return null;
  const totalPages = Math.max(1, Math.ceil(total / size));
  if (totalPages <= 1) {
    return <div className={styles.info}>共 {total} 条</div>;
  }
  const pages = pageNumbers(page, totalPages);

  return (
    <div className={styles.wrapper}>
      <div className={styles.info}>
        共 {total} 条 · 第 {page} / {totalPages} 页
      </div>
      <div className={styles.pager}>
        <button
          className={styles.btn}
          disabled={page <= 1}
          onClick={() => onChange(page - 1)}
          aria-label="上一页"
        >
          上一页
        </button>
        {pages.map((p, idx) =>
          p === 0 ? (
            <span key={`gap-${idx}`} className={styles.gap}>
              …
            </span>
          ) : (
            <button
              key={p}
              className={`${styles.btn} ${p === page ? styles.active : ''}`}
              onClick={() => p !== page && onChange(p)}
            >
              {p}
            </button>
          )
        )}
        <button
          className={styles.btn}
          disabled={page >= totalPages}
          onClick={() => onChange(page + 1)}
          aria-label="下一页"
        >
          下一页
        </button>
      </div>
    </div>
  );
}
