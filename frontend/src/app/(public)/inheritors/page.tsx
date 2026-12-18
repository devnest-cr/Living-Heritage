'use client';

import Link from 'next/link';
import { useEffect, useState } from 'react';
import { InheritorCard } from '@/components/ContentCards';
import Pagination from '@/components/Pagination';
import { HeritageLevel, InheritorCardView, PageResult } from '@/lib/types';
import { HERITAGE_LEVEL_LABELS, HERITAGE_LEVEL_OPTIONS } from '@/lib/utils';
import { getInheritors } from '@/services/content';
import { toast } from '@/components/Toast';
import styles from '../public.module.css';

const PAGE_SIZE = 12;

interface Filters {
  keyword: string;
  level: HeritageLevel | '';
  region: string;
  sort: 'latest' | 'popular';
  itemId: number | undefined;
}

const EMPTY: Filters = { keyword: '', level: '', region: '', sort: 'latest', itemId: undefined };

export default function InheritorsPage() {
  const [filters, setFilters] = useState<Filters>(EMPTY);
  const [draftKeyword, setDraftKeyword] = useState('');
  const [draftRegion, setDraftRegion] = useState('');
  const [page, setPage] = useState(1);
  const [data, setData] = useState<PageResult<InheritorCardView>>({
    records: [],
    total: 0,
    page: 1,
    size: PAGE_SIZE,
  });
  const [loading, setLoading] = useState(true);

  useEffect(() => {
    queueMicrotask(() => {
      const sp = new URLSearchParams(window.location.search);
      const itemId = sp.get('itemId');
      const keyword = sp.get('keyword') || '';
      if (itemId || keyword) {
        setFilters((f) => ({ ...f, itemId: itemId ? Number(itemId) : undefined, keyword }));
        setDraftKeyword(keyword);
      }
    });
  }, []);

  useEffect(() => {
    let cancelled = false;
    queueMicrotask(() => {
      if (cancelled) return;
      setLoading(true);
      getInheritors({
        keyword: filters.keyword || undefined,
        level: filters.level || undefined,
        region: filters.region || undefined,
        itemId: filters.itemId,
        sort: filters.sort,
        page,
        size: PAGE_SIZE,
      })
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
  }, [filters, page]);

  const apply = (patch: Partial<Filters>) => {
    setFilters((prev) => ({ ...prev, ...patch }));
    setPage(1);
  };

  const reset = () => {
    setFilters(EMPTY);
    setDraftKeyword('');
    setDraftRegion('');
    setPage(1);
    window.history.replaceState(null, '', '/inheritors');
  };

  const hasFilter = filters.keyword || filters.level || filters.region || filters.itemId;

  return (
    <div className="page">
      <div className="container">
        <div className="page-head">
          <div>
            <h1 className="page-title">传承人</h1>
            <p className="page-desc">走近非遗代表性传承人，聆听他们与技艺相伴一生的故事</p>
          </div>
        </div>

        {filters.itemId && (
          <div className="alert alert-info mb-16 flex-between">
            <span>当前仅展示与该展品相关联的传承人</span>
            <button className="btn btn-outline btn-sm" onClick={reset}>
              查看全部传承人
            </button>
          </div>
        )}

        <form
          className={styles.filterBar}
          onSubmit={(e) => {
            e.preventDefault();
            apply({ keyword: draftKeyword.trim(), region: draftRegion.trim() });
          }}
        >
          <div className={styles.searchGroup}>
            <input
              className={`input ${styles.searchInput}`}
              placeholder="搜索传承人姓名或关键词…"
              value={draftKeyword}
              onChange={(e) => setDraftKeyword(e.target.value)}
            />
            <button className="btn btn-primary" type="submit">
              搜索
            </button>
          </div>

          <select
            className="select"
            value={filters.level}
            onChange={(e) => apply({ level: e.target.value as HeritageLevel | '' })}
            aria-label="保护级别"
          >
            <option value="">全部级别</option>
            {HERITAGE_LEVEL_OPTIONS.map((lv) => (
              <option key={lv} value={lv}>
                {HERITAGE_LEVEL_LABELS[lv]}
              </option>
            ))}
          </select>

          <input
            className="input"
            placeholder="地区，如 江苏省"
            value={draftRegion}
            onChange={(e) => setDraftRegion(e.target.value)}
            onBlur={() => {
              if (draftRegion.trim() !== filters.region) apply({ region: draftRegion.trim() });
            }}
            style={{ width: 140 }}
          />

          <select
            className="select"
            value={filters.sort}
            onChange={(e) => apply({ sort: e.target.value as 'latest' | 'popular' })}
            aria-label="排序"
          >
            <option value="latest">最新发布</option>
            <option value="popular">最受欢迎</option>
          </select>

          {hasFilter && (
            <button type="button" className="btn btn-ghost btn-sm" onClick={reset}>
              重置
            </button>
          )}
        </form>

        <div className={styles.resultBar}>
          <span className={styles.resultCount}>
            共找到 <strong>{data.total}</strong> 位传承人
          </span>
        </div>

        {loading ? (
          <div className={styles.grid}>
            {Array.from({ length: 6 }).map((_, i) => (
              <div key={i} className={`skeleton ${styles.skeletonCard}`} />
            ))}
          </div>
        ) : data.records.length === 0 ? (
          <div className="empty">
            <div className="empty-icon">◉</div>
            <div className="empty-title">没有找到符合条件的传承人</div>
            {hasFilter && (
              <button className="btn btn-outline btn-sm mt-12" onClick={reset}>
                清空筛选
              </button>
            )}
          </div>
        ) : (
          <div className={styles.grid}>
            {data.records.map((p) => (
              <InheritorCard key={p.id} person={p} />
            ))}
          </div>
        )}

        <Pagination page={page} size={PAGE_SIZE} total={data.total} onChange={setPage} />

        <div className="mt-24">
          <Link href="/items" className="btn-link">
            ← 去浏览非遗展品
          </Link>
        </div>
      </div>
    </div>
  );
}
