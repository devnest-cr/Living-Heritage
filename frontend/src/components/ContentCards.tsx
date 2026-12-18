import Link from 'next/link';
import {
  ExhibitionCardView,
  InheritorCardView,
  ItemCardView,
} from '@/lib/types';
import {
  exhibitionPhase,
  formatDate,
  formatMonthDay,
  formatNumber,
  initialOf,
  levelBadgeClass,
} from '@/lib/utils';
import styles from './ContentCards.module.css';

export function ItemCard({ item }: { item: ItemCardView }) {
  return (
    <Link href={`/items/${item.id}`} className={styles.card}>
      <div className={`${styles.cover} ${styles.coverItem}`}>
        <span className={styles.pattern} aria-hidden />
        <span className={styles.seal}>{initialOf(item.name)}</span>
        {item.levelLabel && (
          <span className={`badge ${levelBadgeClass(item.level)} ${styles.topBadge}`}>
            {item.levelLabel}
          </span>
        )}
        {item.categoryName && <span className={styles.categoryTag}>{item.categoryName}</span>}
      </div>
      <div className={styles.body}>
        <h3 className={styles.name}>{item.name}</h3>
        <div className={styles.metaRow}>
          {item.region && <span>◎ {item.region}</span>}
          {item.publishedAt && <span>{formatDate(item.publishedAt)}</span>}
        </div>
        <p className={styles.summary}>{item.summary || '暂无简介'}</p>
        <div className={styles.foot}>
          <span>浏览 {formatNumber(item.viewCount)}</span>
          <span className={styles.more}>查看详情 →</span>
        </div>
      </div>
    </Link>
  );
}

export function InheritorCard({ person }: { person: InheritorCardView }) {
  return (
    <Link href={`/inheritors/${person.id}`} className={styles.card}>
      <div className={`${styles.cover} ${styles.coverPerson}`}>
        <span className={styles.pattern} aria-hidden />
        <span className={`${styles.seal} ${styles.sealRound}`}>
          {initialOf(person.name)}
        </span>
        {person.levelLabel && (
          <span className={`badge ${levelBadgeClass(person.level)} ${styles.topBadge}`}>
            {person.levelLabel}
          </span>
        )}
        {person.birthYear && <span className={styles.categoryTag}>{person.birthYear} 年生</span>}
      </div>
      <div className={styles.body}>
        <h3 className={styles.name}>{person.name}</h3>
        <div className={styles.metaRow}>
          {person.region && <span>◎ {person.region}</span>}
          <span>传承人</span>
        </div>
        <p className={styles.summary}>{person.summary || '暂无简介'}</p>
        <div className={styles.foot}>
          <span>浏览 {formatNumber(person.viewCount)}</span>
          <span className={styles.more}>查看详情 →</span>
        </div>
      </div>
    </Link>
  );
}

export function ExhibitionCard({ exhibition }: { exhibition: ExhibitionCardView }) {
  const phase = exhibitionPhase(exhibition.startDate, exhibition.endDate);
  const range =
    exhibition.startDate || exhibition.endDate
      ? `${formatMonthDay(exhibition.startDate)} — ${formatMonthDay(exhibition.endDate)}`
      : '长期展出';
  return (
    <Link
      href={`/exhibitions/${exhibition.id}`}
      className={`${styles.card} ${styles.exhibitionCard}`}
    >
      <div className={`${styles.cover} ${styles.coverExhibition}`}>
        <span className={styles.pattern} aria-hidden />
        <span className={styles.exhibitionDate}>{range}</span>
        <span className={`badge ${phase.className} ${styles.topBadge}`}>{phase.label}</span>
        <span className={styles.exhibitionTitle}>{exhibition.name}</span>
      </div>
      <div className={styles.body}>
        {exhibition.subtitle && <div className={styles.subtitle}>{exhibition.subtitle}</div>}
        <p className={styles.summary}>{exhibition.summary || '暂无简介'}</p>
        <div className={styles.foot}>
          <span>浏览 {formatNumber(exhibition.viewCount)}</span>
          <span className={styles.more}>进入展览 →</span>
        </div>
      </div>
    </Link>
  );
}
