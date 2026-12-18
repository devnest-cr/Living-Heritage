'use client';

import Link from 'next/link';
import { useEffect, useState } from 'react';
import Comments from '@/components/Comments';
import FavoriteButton from '@/components/FavoriteButton';
import { ItemCard } from '@/components/ContentCards';
import { InheritorDetailView } from '@/lib/types';
import { formatDate, formatNumber, initialOf, levelBadgeClass } from '@/lib/utils';
import { getInheritor } from '@/services/content';
import styles from '../../public.module.css';

export default function InheritorDetail({ id }: { id: number }) {
  const [person, setPerson] = useState<InheritorDetailView | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  useEffect(() => {
    let cancelled = false;
    queueMicrotask(() => {
      if (cancelled) return;
      if (!id || Number.isNaN(id)) {
        setError('传承人不存在');
        setLoading(false);
        return;
      }
      setLoading(true);
      getInheritor(id)
        .then((res) => {
          if (!cancelled) setPerson(res);
        })
        .catch((err) => {
          if (!cancelled) setError(err instanceof Error ? err.message : '传承人不存在');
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
            传承人信息加载中…
          </div>
        </div>
      </div>
    );
  }

  if (error || !person) {
    return (
      <div className="page">
        <div className="container">
          <div className={styles.notFound}>
            <div className={styles.notFoundIcon}>空</div>
            <h2>传承人不存在或尚未发布</h2>
            <p>{error || '该传承人信息可能已下架'}</p>
            <Link href="/inheritors" className="btn btn-primary">
              返回传承人列表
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
          <Link href="/inheritors">传承人</Link>
          <span className={styles.breadcrumbSep}>/</span>
          <span>{person.name}</span>
        </nav>

        <header className={styles.detailHead}>
          <div className={styles.detailHeadInner}>
            <div className={`${styles.detailSeal} ${styles.detailSealRound}`}>
              {initialOf(person.name)}
            </div>
            <div className={styles.detailTitleWrap}>
              <div className={styles.detailBadges}>
                {person.levelLabel && (
                  <span className={`badge ${levelBadgeClass(person.level)}`}>
                    {person.levelLabel}
                  </span>
                )}
                {person.birthYear && (
                  <span className={`badge ${styles.detailSealLight}`}>
                    {person.birthYear} 年出生
                  </span>
                )}
                {person.region && (
                  <span className={`badge ${styles.detailSealLight}`}>◎ {person.region}</span>
                )}
              </div>
              <h1 className={styles.detailTitle}>{person.name}</h1>
              <div className={styles.detailMeta}>
                <span>浏览 {formatNumber(person.viewCount)} 次</span>
                {person.publishedAt && <span>发布于 {formatDate(person.publishedAt)}</span>}
              </div>
            </div>
          </div>
        </header>

        <div className={styles.detailBody}>
          <div>
            <article className={styles.article}>
              {person.summary && (
                <div className={styles.summaryBox}>
                  <div className={styles.summaryBoxTitle}>人物简介</div>
                  <p className={styles.summaryBoxText}>{person.summary}</p>
                </div>
              )}

              {person.content ? (
                <div
                  className="prose"
                  dangerouslySetInnerHTML={{ __html: person.content }}
                />
              ) : (
                <div className="empty">
                  <div className="empty-icon">文</div>
                  <div className="empty-title">暂未填写生平介绍</div>
                </div>
              )}

              {person.items && person.items.length > 0 && (
                <div className={styles.articleSection}>
                  <h2 className={styles.articleSectionTitle}>相关非遗展品</h2>
                  <div className={styles.grid4}>
                    {person.items.map((item) => (
                      <ItemCard key={item.id} item={item} />
                    ))}
                  </div>
                </div>
              )}

              <Comments type="INHERITOR" targetId={person.id} />
            </article>
          </div>

          <aside className={styles.side}>
            <div className={styles.sideCard}>
              <div className={styles.sideTitle}>人物信息</div>
              <div className={styles.sideRow}>
                <span className={styles.sideLabel}>保护级别</span>
                <span className={styles.sideValue}>{person.levelLabel || '—'}</span>
              </div>
              <div className={styles.sideRow}>
                <span className={styles.sideLabel}>所在地区</span>
                <span className={styles.sideValue}>{person.region || '—'}</span>
              </div>
              <div className={styles.sideRow}>
                <span className={styles.sideLabel}>出生年份</span>
                <span className={styles.sideValue}>
                  {person.birthYear ? `${person.birthYear} 年` : '—'}
                </span>
              </div>
              <div className={styles.sideRow}>
                <span className={styles.sideLabel}>浏览次数</span>
                <span className={styles.sideValue}>{formatNumber(person.viewCount)}</span>
              </div>
            </div>

            <div className={styles.sideActions}>
              <FavoriteButton type="INHERITOR" targetId={person.id} />
              <Link href="/inheritors" className="btn btn-outline btn-block">
                ← 返回传承人列表
              </Link>
            </div>
          </aside>
        </div>
      </div>
    </div>
  );
}
