'use client';

import Link from 'next/link';
import { useEffect, useState } from 'react';
import Comments from '@/components/Comments';
import FavoriteButton from '@/components/FavoriteButton';
import { InheritorCard } from '@/components/ContentCards';
import {
  InheritorCardView,
  ItemDetailView,
} from '@/lib/types';
import {
  formatDate,
  formatNumber,
  initialOf,
  levelBadgeClass,
} from '@/lib/utils';
import { getInheritors, getItem } from '@/services/content';
import styles from '../../public.module.css';

export default function ItemDetail({ id }: { id: number }) {
  const [item, setItem] = useState<ItemDetailView | null>(null);
  const [inheritors, setInheritors] = useState<InheritorCardView[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  useEffect(() => {
    let cancelled = false;
    queueMicrotask(() => {
      if (cancelled) return;
      if (!id || Number.isNaN(id)) {
        setError('展品不存在');
        setLoading(false);
        return;
      }
      setLoading(true);
      getItem(id)
        .then((res) => {
          if (!cancelled) setItem(res);
        })
        .catch((err) => {
          if (!cancelled) setError(err instanceof Error ? err.message : '展品不存在');
        })
        .finally(() => {
          if (!cancelled) setLoading(false);
        });
      getInheritors({ itemId: id, size: 4 })
        .then((res) => {
          if (!cancelled) setInheritors(res.records);
        })
        .catch(() => undefined);
    });
    return () => {
      cancelled = true;
    };
  }, [id]);

  if (loading) {
    return (
      <div className="page">
        <div className="container">
          <div className="loading-block">
            <span className="spinner" />
            展品加载中…
          </div>
        </div>
      </div>
    );
  }

  if (error || !item) {
    return (
      <div className="page">
        <div className="container">
          <div className={styles.notFound}>
            <div className={styles.notFoundIcon}>空</div>
            <h2>展品不存在或尚未发布</h2>
            <p>{error || '该展品可能已下架'}</p>
            <Link href="/items" className="btn btn-primary">
              返回展品列表
            </Link>
          </div>
        </div>
      </div>
    );
  }

  return (
    <div className="page">
      <div className="container">
        <nav className={styles.breadcrumb}>
          <Link href="/">首页</Link>
          <span className={styles.breadcrumbSep}>/</span>
          <Link href="/items">展品</Link>
          <span className={styles.breadcrumbSep}>/</span>
          <span>{item.name}</span>
        </nav>

        <header className={styles.detailHead}>
          <div className={styles.detailHeadInner}>
            <div className={styles.detailSeal}>{initialOf(item.name)}</div>
            <div className={styles.detailTitleWrap}>
              <div className={styles.detailBadges}>
                {item.categoryName && (
                  <span className={`badge badge-gold ${styles.detailSealLight}`}>
                    {item.categoryName}
                  </span>
                )}
                {item.levelLabel && (
                  <span className={`badge ${levelBadgeClass(item.level)}`}>{item.levelLabel}</span>
                )}
                {item.region && (
                  <span className={`badge ${styles.detailSealLight}`}>◎ {item.region}</span>
                )}
              </div>
              <h1 className={styles.detailTitle}>{item.name}</h1>
              <div className={styles.detailMeta}>
                <span>浏览 {formatNumber(item.viewCount)} 次</span>
                {item.publishedAt && <span>发布于 {formatDate(item.publishedAt)}</span>}
              </div>
            </div>
          </div>
        </header>

        <div className={styles.detailBody}>
          <div>
            <article className={styles.article}>
              {item.summary && (
                <div className={styles.summaryBox}>
                  <div className={styles.summaryBoxTitle}>展品简介</div>
                  <p className={styles.summaryBoxText}>{item.summary}</p>
                </div>
              )}

              {item.content ? (
                <div
                  className="prose"
                  dangerouslySetInnerHTML={{ __html: item.content }}
                />
              ) : (
                <div className="empty">
                  <div className="empty-icon">文</div>
                  <div className="empty-title">暂未填写详细内容</div>
                </div>
              )}

              <Comments type="ITEM" targetId={item.id} />
            </article>
          </div>

          <aside className={styles.side}>
            <div className={styles.sideCard}>
              <div className={styles.sideTitle}>展品信息</div>
              <div className={styles.sideRow}>
                <span className={styles.sideLabel}>分类</span>
                <span className={styles.sideValue}>{item.categoryName || '—'}</span>
              </div>
              <div className={styles.sideRow}>
                <span className={styles.sideLabel}>保护级别</span>
                <span className={styles.sideValue}>{item.levelLabel || '—'}</span>
              </div>
              <div className={styles.sideRow}>
                <span className={styles.sideLabel}>流布地区</span>
                <span className={styles.sideValue}>{item.region || '—'}</span>
              </div>
              <div className={styles.sideRow}>
                <span className={styles.sideLabel}>浏览次数</span>
                <span className={styles.sideValue}>{formatNumber(item.viewCount)}</span>
              </div>
            </div>

            <div className={styles.sideActions}>
              <FavoriteButton type="ITEM" targetId={item.id} />
              <Link href="/items" className="btn btn-outline btn-block">
                ← 返回展品列表
              </Link>
            </div>
          </aside>
        </div>

        {inheritors.length > 0 && (
          <section className={styles.relatedSection}>
            <div className={styles.relatedHead}>
              <h2 className={styles.relatedTitle}>相关传承人</h2>
              <Link href={`/inheritors?itemId=${item.id}`} className="btn-link">
                查看全部 →
              </Link>
            </div>
            <div className={styles.relatedGrid}>
              {inheritors.map((p) => (
                <InheritorCard key={p.id} person={p} />
              ))}
            </div>
          </section>
        )}
      </div>
    </div>
  );
}
