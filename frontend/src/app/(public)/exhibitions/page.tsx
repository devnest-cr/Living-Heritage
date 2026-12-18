'use client';

import { useEffect, useState } from 'react';
import { ExhibitionCard } from '@/components/ContentCards';
import Pagination from '@/components/Pagination';
import { ExhibitionCardView, PageResult } from '@/lib/types';
import { getExhibitions } from '@/services/content';
import { toast } from '@/components/Toast';
import styles from '../public.module.css';

const PAGE_SIZE = 12;

export default function ExhibitionsPage() {
  const [keyword, setKeyword] = useState('');
  const [draft, setDraft] = useState('');
  const [sort, setSort] = useState<'latest' | 'popular'>('latest');
  const [page, setPage] = useState(1);
  const [data, setData] = useState<PageResult<ExhibitionCardView>>({
    records: [],
    total: 0,
    page: 1,
    size: PAGE_SIZE,
  });
  const [loading, setLoading] = useState(true);

  useEffect(() => {
    let cancelled = false;
    queueMicrotask(() => {
      if (cancelled) return;
      setLoading(true);
      getExhibitions({ keyword: keyword || undefined, sort, page, size: PAGE_SIZE })
        .then((res) => {
          if (!cancelled) setData(res);
        })
        .catch((err) => {
          if (!cancelled) toast.error(err instanceof Error ? err.message : '加载失败');
        })
        .finally(() => {
          if (!cancelled) setLoading(false);
        });
    });
    return () => {
      cancelled = true;
    };
  }, [keyword, sort, page]);

  return (
    <div className="page">
      <div className="container">
        <div className="page-head">
          <div>
            <h1 className="page-title">专题展览</h1>
            <p className="page-desc">以主题策展串联非遗项目，在展览动线中感受文化的脉络与温度</p>
          </div>
        </div>

        <form
          className={styles.filterBar}
          onSubmit={(e) => {
            e.preventDefault();
            setKeyword(draft.trim());
            setPage(1);
          }}
        >
          <div className={styles.searchGroup}>
            <input
              className={`input ${styles.searchInput}`}
              placeholder="搜索展览名称或关键词…"
              value={draft}
              onChange={(e) => setDraft(e.target.value)}
            />
            <button className="btn btn-primary" type="submit">
              搜索
            </button>
          </div>
          <select
            className="select"
            value={sort}
            onChange={(e) => {
              setSort(e.target.value as 'latest' | 'popular');
              setPage(1);
            }}
            aria-label="排序"
          >
            <option value="latest">最新发布</option>
            <option value="popular">最受欢迎</option>
          </select>
          {(keyword || sort !== 'latest') && (
            <button
              type="button"
              className="btn btn-ghost btn-sm"
              onClick={() => {
                setDraft('');
                setKeyword('');
                setSort('latest');
                setPage(1);
              }}
            >
              重置
            </button>
          )}
        </form>

        <div className={styles.resultBar}>
          <span className={styles.resultCount}>
            共找到 <strong>{data.total}</strong> 个展览
          </span>
        </div>

        {loading ? (
          <div className={styles.grid}>
            {Array.from({ length: 3 }).map((_, i) => (
              <div key={i} className={`skeleton ${styles.skeletonCard}`} />
            ))}
          </div>
        ) : data.records.length === 0 ? (
          <div className="empty">
            <div className="empty-icon">▤</div>
            <div className="empty-title">没有找到符合条件的展览</div>
            <p className="text-sm">换个关键词试试，或查看全部展览</p>
          </div>
        ) : (
          <div className={styles.grid}>
            {data.records.map((ex) => (
              <ExhibitionCard key={ex.id} exhibition={ex} />
            ))}
          </div>
        )}

        <Pagination page={page} size={PAGE_SIZE} total={data.total} onChange={setPage} />
      </div>
    </div>
  );
}
