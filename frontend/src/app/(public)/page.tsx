'use client';

import Link from 'next/link';
import { useEffect, useState } from 'react';
import { ExhibitionCard, InheritorCard, ItemCard } from '@/components/ContentCards';
import {
  CategoryView,
  DistributionView,
  ExhibitionCardView,
  InheritorCardView,
  ItemCardView,
  PublicOverviewView,
  RankingView,
} from '@/lib/types';
import {
  CONTENT_TYPE_PATHS,
  formatNumber,
} from '@/lib/utils';
import {
  getCategories,
  getDistribution,
  getExhibitions,
  getInheritors,
  getItems,
  getPublicOverview,
  getRanking,
} from '@/services/content';
import styles from './Home.module.css';

const RANKING_TABS: { value: '' | 'ITEM' | 'INHERITOR' | 'EXHIBITION'; label: string }[] = [
  { value: '', label: '综合' },
  { value: 'ITEM', label: '展品' },
  { value: 'INHERITOR', label: '传承人' },
  { value: 'EXHIBITION', label: '展览' },
];

export default function HomePage() {
  const [overview, setOverview] = useState<PublicOverviewView | null>(null);
  const [items, setItems] = useState<ItemCardView[]>([]);
  const [exhibitions, setExhibitions] = useState<ExhibitionCardView[]>([]);
  const [inheritors, setInheritors] = useState<InheritorCardView[]>([]);
  const [categories, setCategories] = useState<CategoryView[]>([]);
  const [distribution, setDistribution] = useState<DistributionView | null>(null);
  const [ranking, setRanking] = useState<RankingView[]>([]);
  const [rankType, setRankType] = useState<'' | 'ITEM' | 'INHERITOR' | 'EXHIBITION'>('');
  const [rankLoading, setRankLoading] = useState(false);

  useEffect(() => {
    getPublicOverview().then(setOverview).catch(() => undefined);
    getItems({ size: 6, sort: 'latest' }).then((r) => setItems(r.records)).catch(() => undefined);
    getExhibitions({ size: 3, sort: 'latest' })
      .then((r) => setExhibitions(r.records))
      .catch(() => undefined);
    getInheritors({ size: 4, sort: 'latest' })
      .then((r) => setInheritors(r.records))
      .catch(() => undefined);
    getCategories().then(setCategories).catch(() => undefined);
    getDistribution().then(setDistribution).catch(() => undefined);
  }, []);

  useEffect(() => {
    queueMicrotask(() => {
      setRankLoading(true);
      getRanking({ type: rankType || undefined, limit: 8 })
        .then(setRanking)
        .catch(() => setRanking([]))
        .finally(() => setRankLoading(false));
    });
  }, [rankType]);

  const stats = [
    { label: '馆藏展品', value: overview?.items ?? 0, unit: '件' },
    { label: '传承人', value: overview?.inheritors ?? 0, unit: '位' },
    { label: '专题展览', value: overview?.exhibitions ?? 0, unit: '场' },
    { label: '累计浏览', value: overview?.totalViews ?? 0, unit: '次' },
  ];

  const topCategories = (distribution?.byCategory || []).slice(0, 6);
  const maxCategory = Math.max(1, ...topCategories.map((c) => c.count));

  return (
    <div>
      {/* Hero */}
      <section className={styles.hero}>
        <div className={styles.heroPattern} aria-hidden />
        <div className={`container ${styles.heroInner}`}>
          <div className={styles.heroCopy}>
            <div className={styles.eyebrow}>
              <span className={styles.eyebrowLine} />
              非物质文化遗产 · 数字展馆
            </div>
            <h1 className={styles.heroTitle}>
              让非遗
              <br />
              被更多人<span className={styles.heroAccent}>看见</span>
            </h1>
            <p className={styles.heroDesc}>
              汇集传统技艺、表演艺术与民俗记忆，用数字化方式记录展品、传承人与专题展览，
              让千年文脉在指尖流转，让匠心故事被更多人听见。
            </p>
            <div className={styles.heroCtas}>
              <Link href="/items" className="btn btn-primary btn-lg">
                浏览展品
              </Link>
              <Link href="/exhibitions" className={`btn btn-lg ${styles.heroGhost}`}>
                探索专题展览
              </Link>
            </div>
            <div className={styles.heroTags}>
              {categories.slice(0, 5).map((cat) => (
                <Link key={cat.id} href={`/items?category=${cat.id}`} className={styles.heroTag}>
                  {cat.name}
                </Link>
              ))}
            </div>
          </div>

          <div className={styles.heroPanel}>
            <div className={styles.heroSeal}>
              <span>非</span>
              <span>遗</span>
            </div>
            <div className={styles.statGrid}>
              {stats.map((s) => (
                <div key={s.label} className={styles.statBox}>
                  <div className={styles.statNum}>
                    {formatNumber(s.value)}
                    <small>{s.unit}</small>
                  </div>
                  <div className={styles.statLabel}>{s.label}</div>
                </div>
              ))}
            </div>
            <div className={styles.heroQuote}>
              <span>“</span>
              见人 · 见物 · 见生活
            </div>
          </div>
        </div>
      </section>

      {/* 精选展品 */}
      <section className={`container ${styles.section}`}>
        <div className={styles.sectionHead}>
          <div>
            <h2 className={styles.sectionTitle}>精选展品</h2>
            <p className={styles.sectionSub}>每一件展品背后，都是一段鲜活的文化记忆</p>
          </div>
          <Link href="/items" className={styles.sectionMore}>
            全部展品 →
          </Link>
        </div>
        {items.length === 0 ? (
          <div className="empty">
            <div className="empty-icon">◈</div>
            <div className="empty-title">暂无已发布的展品</div>
            内容审核通过后将在这里展示
          </div>
        ) : (
          <div className={styles.grid}>
            {items.map((item) => (
              <ItemCard key={item.id} item={item} />
            ))}
          </div>
        )}
      </section>

      {/* 专题展览 */}
      <section className={styles.band}>
        <div className={`container ${styles.sectionInner}`}>
          <div className={styles.sectionHead}>
            <div>
              <h2 className={styles.sectionTitle}>专题展览</h2>
              <p className={styles.sectionSub}>沿着策展人的动线，走入非遗的当代表达</p>
            </div>
            <Link href="/exhibitions" className={styles.sectionMore}>
              全部展览 →
            </Link>
          </div>
          {exhibitions.length === 0 ? (
            <div className="empty">
              <div className="empty-icon">▤</div>
              <div className="empty-title">暂无已发布的展览</div>
              敬请期待策展团队的新展览
            </div>
          ) : (
            <div className={styles.grid3}>
              {exhibitions.map((ex) => (
                <ExhibitionCard key={ex.id} exhibition={ex} />
              ))}
            </div>
          )}
        </div>
      </section>

      {/* 传承人 */}
      <section className={`container ${styles.section}`}>
        <div className={styles.sectionHead}>
          <div>
            <h2 className={styles.sectionTitle}>匠心传承人</h2>
            <p className={styles.sectionSub}>择一事，终一生，他们是非遗的守护者</p>
          </div>
          <Link href="/inheritors" className={styles.sectionMore}>
            全部传承人 →
          </Link>
        </div>
        {inheritors.length === 0 ? (
          <div className="empty">
            <div className="empty-icon">◉</div>
            <div className="empty-title">暂无已发布的传承人</div>
            传承人资料审核通过后将在这里展示
          </div>
        ) : (
          <div className={styles.grid4}>
            {inheritors.map((p) => (
              <InheritorCard key={p.id} person={p} />
            ))}
          </div>
        )}
      </section>

      {/* 排行 & 分布 */}
      <section className={`container ${styles.bottomGrid}`}>
        <div className={styles.panel}>
          <div className={styles.panelHead}>
            <h2 className={styles.panelTitle}>热门浏览排行</h2>
            <div className={styles.rankTabs}>
              {RANKING_TABS.map((t) => (
                <button
                  key={t.value}
                  className={`${styles.rankTab} ${rankType === t.value ? styles.rankTabActive : ''}`}
                  onClick={() => setRankType(t.value)}
                >
                  {t.label}
                </button>
              ))}
            </div>
          </div>
          {rankLoading ? (
            <div className="loading-block">加载中…</div>
          ) : ranking.length === 0 ? (
            <div className={styles.panelEmpty}>暂无浏览数据</div>
          ) : (
            <ol className={styles.rankList}>
              {ranking.map((r, idx) => (
                <li key={`${r.type}-${r.id}`} className={styles.rankItem}>
                  <span
                    className={`${styles.rankNo} ${idx < 3 ? styles.rankTop : ''}`}
                  >
                    {idx + 1}
                  </span>
                  <Link
                    href={`/${CONTENT_TYPE_PATHS[r.type]}/${r.id}`}
                    className={styles.rankName}
                  >
                    {r.name}
                  </Link>
                  <span className={styles.rankType}>{r.typeLabel}</span>
                  <span className={styles.rankViews}>{formatNumber(r.viewCount)} 次</span>
                </li>
              ))}
            </ol>
          )}
        </div>

        <div className={styles.panel}>
          <div className={styles.panelHead}>
            <h2 className={styles.panelTitle}>展品分类分布</h2>
          </div>
          {topCategories.length === 0 ? (
            <div className={styles.panelEmpty}>暂无分类统计</div>
          ) : (
            <div className={styles.distList}>
              {topCategories.map((c) => (
                <div key={c.key} className={styles.distRow}>
                  <span className={styles.distName}>{c.label}</span>
                  <div className={styles.distTrack}>
                    <div
                      className={styles.distFill}
                      style={{ width: `${Math.max(6, (c.count / maxCategory) * 100)}%` }}
                    />
                  </div>
                  <span className={styles.distCount}>{c.count}</span>
                </div>
              ))}
            </div>
          )}
          <div className={styles.reserveCard}>
            <div>
              <div className={styles.reserveTitle}>预约到馆参观</div>
              <div className={styles.reserveDesc}>选择开放时段，凭预约码入馆核销</div>
            </div>
            <Link href="/reservations" className="btn btn-primary btn-sm">
              立即预约
            </Link>
          </div>
        </div>
      </section>
    </div>
  );
}
