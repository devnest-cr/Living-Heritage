'use client';

import { useEffect, useState } from 'react';
import { ItemCard } from '@/components/ContentCards';
import Pagination from '@/components/Pagination';
import { CategoryView, HeritageLevel, ItemCardView, PageResult } from '@/lib/types';
import {
  HERITAGE_LEVEL_LABELS,
  HERITAGE_LEVEL_OPTIONS,
} from '@/lib/utils';
import { getCategories, getItems } from '@/services/content';
import { toast } from '@/components/Toast';
import styles from '../public.module.css';

const PAGE_SIZE = 12;

interface Filters {
  keyword: string;
  category: string;
  level: HeritageLevel | '';
  region: string;
  sort: 'latest' | 'popular';
}

const EMPTY_FILTERS: Filters = {
  keyword: '',
  category: '',
  level: '',
  region: '',
  sort: 'latest',
};

export default function ItemsPage() {
  const [categories, setCategories] = useState<CategoryView[]>([]);
  const [filters, setFilters] = useState<Filters>(EMPTY_FILTERS);
  const [draftKeyword, setDraftKeyword] = useState('');
  const [draftRegion, setDraftRegion] = useState('');
  const [page, setPage] = useState(1);
  const [data, setData] = useState<PageResult<ItemCardView>>({
    records: [],
    total: 0,
    page: 1,
    size: PAGE_SIZE,
  });
  const [loading, setLoading] = useState(true);

  useEffect(() => {
    queueMicrotask(() => {
      getCategories().then(setCategories).catch(() => undefined);
      // 读取地址栏里的分类参数（首页分类入口）
      const sp = new URLSearchParams(window.location.search);
      const cat = sp.get('category');
      const kw = sp.get('keyword');
      if (cat || kw) {
        setFilters((f) => ({ ...f, category: cat || '', keyword: kw || '' }));
        setDraftKeyword(kw || '');
      }
    });
  }, []);

  useEffect(() => {
    let cancelled = false;
    queueMicrotask(() => {
      if (cancelled) return;
      setLoading(true);
      getItems({
        keyword: filters.keyword || undefined,
        category: filters.category || undefined,
        level: filters.level || undefined,
        region: filters.region || undefined,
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

  const handleSearch = (e: React.FormEvent) => {
    e.preventDefault();
    apply({ keyword: draftKeyword.trim(), region: draftRegion.trim() });
  };

  const reset = () => {
    setFilters(EMPTY_FILTERS);
    setDraftKeyword('');
    setDraftRegion('');
    setPage(1);
    window.history.replaceState(null, '', '/items');
  };

  const hasFilter =
    filters.keyword ||
    filters.category ||
    filters.level ||
    filters.region ||
    filters.sort !== 'latest';

  return (
    <div className="page">
      <div className="container">
        <div className="page-head">
          <div>
            <h1 className="page-title">非遗展品</h1>
            <p className="page-desc">探索已发布的非遗代表性项目，了解它们的历史、技艺与传承</p>
          </div>
        </div>

        <form className={styles.filterBar} onSubmit={handleSearch}>
          <div className={styles.searchGroup}>
            <input
              className={`input ${styles.searchInput}`}
              placeholder="搜索展品名称或关键词…"
              value={draftKeyword}
              onChange={(e) => setDraftKeyword(e.target.value)}
            />
            <button className="btn btn-primary" type="submit">
              搜索
            </button>
          </div>

          <select
            className="select"
            value={filters.category}
            onChange={(e) => apply({ category: e.target.value })}
            aria-label="分类"
          >
            <option value="">全部分类</option>
            {categories.map((c) => (
              <option key={c.id} value={c.id}>
                {c.name}
              </option>
            ))}
          </select>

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
            placeholder="地区，如 浙江省"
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
            共找到 <strong>{data.total}</strong> 件展品
          </span>
          {!loading && data.records.length > 0 && (
            <span>第 {data.page} 页 · 每页 {PAGE_SIZE} 条</span>
          )}
        </div>

        {loading ? (
          <div className={styles.grid}>
            {Array.from({ length: 6 }).map((_, i) => (
              <div key={i} className={`skeleton ${styles.skeletonCard}`} />
            ))}
          </div>
        ) : data.records.length === 0 ? (
          <div className="empty">
            <div className="empty-icon">◈</div>
            <div className="empty-title">没有找到符合条件的展品</div>
            <p className="text-sm">试试更换关键词或清空筛选条件</p>
            {hasFilter && (
              <button className="btn btn-outline btn-sm mt-12" onClick={reset}>
                清空筛选
              </button>
            )}
          </div>
        ) : (
          <div className={styles.grid}>
            {data.records.map((item) => (
              <ItemCard key={item.id} item={item} />
            ))}
          </div>
        )}

        <Pagination page={page} size={PAGE_SIZE} total={data.total} onChange={setPage} />
      </div>
    </div>
  );
}
