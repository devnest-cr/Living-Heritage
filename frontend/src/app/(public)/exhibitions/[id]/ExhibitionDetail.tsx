'use client';

import Link from 'next/link';
import { useEffect, useState } from 'react';
import Comments from '@/components/Comments';
import FavoriteButton from '@/components/FavoriteButton';
import { ExhibitionDetailView } from '@/lib/types';
import {
  exhibitionPhase,
  formatDate,
  formatDateISO,
  formatNumber,
  levelBadgeClass,
} from '@/lib/utils';
import { getExhibition } from '@/services/content';
import styles from '../../public.module.css';

export default function ExhibitionDetail({ id }: { id: number }) {
  const [ex, setEx] = useState<ExhibitionDetailView | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  useEffect(() => {
    let cancelled = false;
    queueMicrotask(() => {
      if (cancelled) return;
      if (!id || Number.isNaN(id)) {
        setError('展览不存在');
        setLoading(false);
        return;
      }
      setLoading(true);
      getExhibition(id)
        .then((res) => {
          if (!cancelled) setEx(res);
        })
        .catch((err) => {
          if (!cancelled) setError(err instanceof Error ? err.message : '展览不存在');
        })
        .finally(() => {
          if (!cancelled) setLoading(false);
        });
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
            展览加载中…
          </div>
        </div>
      </div>
    );
  }

  if (error || !ex) {
    return (
      <div className="page">
        <div className="container">
          <div className={styles.notFound}>
            <div className={styles.notFoundIcon}>空</div>
            <h2>展览不存在或尚未发布</h2>
            <p>{error || '该展览可能已下架'}</p>
            <Link href="/exhibitions" className="btn btn-primary">
              返回展览列表
            </Link>
          </div>
        </div>
      </div>
    );
  }

  const phase = exhibitionPhase(ex.startDate, ex.endDate);

  return (
    <div className="page">
      <div className="container">
        <nav className={styles.breadcrumb}>
          <Link href="/">首页</Link>
          <span className={styles.breadcrumbSep}>/</span>
          <Link href="/exhibitions">展览</Link>
          <span className={styles.breadcrumbSep}>/</span>
          <span>{ex.name}</span>
        </nav>

        <header className={styles.detailHead}>
          <div className={styles.detailHeadInner}>
            <div className={`${styles.detailSeal} ${styles.detailSealEx}`}>展</div>
            <div className={styles.detailTitleWrap}>
              <div className={styles.detailBadges}>
                <span className={`badge ${phase.className}`}>{phase.label}</span>
                {(ex.startDate || ex.endDate) && (
                  <span className={`badge ${styles.detailSealLight}`}>
                    {ex.startDate ? formatDate(ex.startDate) : '即日起'} —{' '}
                    {ex.endDate ? formatDate(ex.endDate) : '长期'}
                  </span>
                )}
              </div>
              <h1 className={styles.detailTitle}>{ex.name}</h1>
              {ex.subtitle && <div className={styles.detailSubtitle}>{ex.subtitle}</div>}
              <div className={styles.detailMeta}>
                <span>共 {ex.items.length} 件展品</span>
                <span>浏览 {formatNumber(ex.viewCount)} 次</span>
                {ex.publishedAt && <span>发布于 {formatDate(ex.publishedAt)}</span>}
              </div>
            </div>
          </div>
        </header>

        <div className={styles.detailBody}>
          <div>
            <article className={styles.article}>
              {ex.summary && (
                <div className={styles.summaryBox}>
                  <div className={styles.summaryBoxTitle}>展览简介</div>
                  <p className={styles.summaryBoxText}>{ex.summary}</p>
                </div>
              )}

              {ex.content ? (
                <div className="prose" dangerouslySetInnerHTML={{ __html: ex.content }} />
              ) : (
                <div className="empty">
                  <div className="empty-icon">文</div>
                  <div className="empty-title">暂未填写展览正文</div>
                </div>
              )}

              {ex.items.length > 0 && (
                <div className={styles.articleSection}>
                  <h2 className={styles.articleSectionTitle}>展览动线 · 展品导览</h2>
                  <ol className={styles.stopList}>
                    {ex.items.map((stop) => (
                      <li key={`${stop.no}-${stop.item.id}`} className={styles.stopItem}>
                        <span className={styles.stopNo}>{stop.no}</span>
                        <div className={styles.stopBody}>
                          <Link href={`/items/${stop.item.id}`} className={styles.stopName}>
                            {stop.item.name}
                          </Link>
                          <div className={styles.stopMeta}>
                            {stop.item.categoryName && <span>{stop.item.categoryName}</span>}
                            {stop.item.levelLabel && (
                              <span className={`badge ${levelBadgeClass(stop.item.level)}`}>
                                {stop.item.levelLabel}
                              </span>
                            )}
                            {stop.item.region && <span>◎ {stop.item.region}</span>}
                          </div>
                          {stop.note && <p className={styles.stopNote}>{stop.note}</p>}
                        </div>
                      </li>
                    ))}
                  </ol>
                </div>
              )}

              <Comments type="EXHIBITION" targetId={ex.id} />
            </article>
          </div>

          <aside className={styles.side}>
            <div className={styles.sideCard}>
              <div className={styles.sideTitle}>展览信息</div>
              <div className={styles.sideRow}>
                <span className={styles.sideLabel}>展期</span>
                <span className={styles.sideValue}>
                  {ex.startDate ? formatDateISO(ex.startDate) : '—'} 至{' '}
                  {ex.endDate ? formatDateISO(ex.endDate) : '—'}
                </span>
              </div>
              <div className={styles.sideRow}>
                <span className={styles.sideLabel}>展品数量</span>
                <span className={styles.sideValue}>{ex.items.length} 件</span>
              </div>
              <div className={styles.sideRow}>
                <span className={styles.sideLabel}>浏览次数</span>
                <span className={styles.sideValue}>{formatNumber(ex.viewCount)}</span>
              </div>
            </div>

            <div className={styles.sideActions}>
              <FavoriteButton type="EXHIBITION" targetId={ex.id} />
              <Link href="/exhibitions" className="btn btn-outline btn-block">
                ← 返回展览列表
              </Link>
            </div>
          </aside>
        </div>
      </div>
    </div>
  );
}
