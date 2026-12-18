'use client';

import Link from 'next/link';
import { usePathname, useRouter } from 'next/navigation';
import { useCallback, useEffect, useState } from 'react';
import { confirmDialog } from '@/components/Confirm';
import Pagination from '@/components/Pagination';
import { toast } from '@/components/Toast';
import { isLoggedIn } from '@/lib/auth';
import { ContentType, FavoriteView, PageResult } from '@/lib/types';
import { formatDateTime } from '@/lib/utils';
import { getMyFavorites, removeFavorite } from '@/services/personal';
import styles from '../user.module.css';

const PAGE_SIZE = 12;

const TYPE_TABS: { value: ContentType | ''; label: string }[] = [
  { value: '', label: '全部' },
  { value: 'ITEM', label: '展品' },
  { value: 'INHERITOR', label: '传承人' },
  { value: 'EXHIBITION', label: '展览' },
];

const TYPE_TAG: Record<ContentType, { char: string; cls: string }> = {
  ITEM: { char: '品', cls: styles.typeItem },
  INHERITOR: { char: '人', cls: styles.typePerson },
  EXHIBITION: { char: '展', cls: styles.typeExhibition },
};

function detailUrl(type: ContentType, id: number): string {
  if (type === 'ITEM') return `/items/${id}`;
  if (type === 'INHERITOR') return `/inheritors/${id}`;
  return `/exhibitions/${id}`;
}

export default function FavoritesPage() {
  const router = useRouter();
  const pathname = usePathname() || '/favorites';
  const [checked, setChecked] = useState(false);
  const [type, setType] = useState<ContentType | ''>('');
  const [page, setPage] = useState(1);
  const [data, setData] = useState<PageResult<FavoriteView>>({
    records: [],
    total: 0,
    page: 1,
    size: PAGE_SIZE,
  });
  const [loading, setLoading] = useState(true);
  const [removingId, setRemovingId] = useState<number | null>(null);

  useEffect(() => {
    queueMicrotask(() => {
      if (!isLoggedIn()) {
        router.replace('/login?redirect=' + encodeURIComponent(pathname));
        return;
      }
      setChecked(true);
    });
  }, [router, pathname]);

  const load = useCallback(async () => {
    setLoading(true);
    try {
      const res = await getMyFavorites({ type: type || undefined, page, size: PAGE_SIZE });
      setData(res);
    } catch (err) {
      toast.error(err instanceof Error ? err.message : '加载失败');
    } finally {
      setLoading(false);
    }
  }, [type, page]);

  useEffect(() => {
    queueMicrotask(() => {
      if (checked) void load();
    });
  }, [checked, load]);

  const handleRemove = async (fav: FavoriteView) => {
    if (!(await confirmDialog({ title: '取消收藏', message: `确定取消收藏「${fav.name}」吗？`, confirmText: '取消收藏' }))) return;
    setRemovingId(fav.id);
    try {
      await removeFavorite(fav.type, fav.targetId);
      toast.success('已取消收藏');
      if (data.records.length === 1 && page > 1) {
        setPage(page - 1);
      } else {
        load();
      }
    } catch (err) {
      toast.error(err instanceof Error ? err.message : '取消失败');
    } finally {
      setRemovingId(null);
    }
  };

  if (!checked) {
    return (
      <div className={`container ${styles.guardLoading}`}>
        <div className="loading-block">
          <span className="spinner" />
          正在校验登录状态…
        </div>
      </div>
    );
  }

  return (
    <div className="page">
      <div className="container">
        <div className="page-head">
          <div>
            <h1 className="page-title">我的收藏</h1>
            <p className="page-desc">收藏的展品、传承人与展览都会出现在这里</p>
          </div>
          <div className="page-actions">
            <Link href="/items" className="btn btn-outline btn-sm">
              去发现更多
            </Link>
          </div>
        </div>

        <div className={styles.tabs}>
          <div className="pill-group">
            {TYPE_TABS.map((t) => (
              <button
                key={t.value}
                className={`pill ${type === t.value ? 'pill-active' : ''}`}
                onClick={() => {
                  setType(t.value);
                  setPage(1);
                }}
              >
                {t.label}
              </button>
            ))}
          </div>
          <span className="text-sm text-muted">共 {data.total} 条收藏</span>
        </div>

        {loading ? (
          <div className="loading-block">
            <span className="spinner" />
            收藏加载中…
          </div>
        ) : data.records.length === 0 ? (
          <div className="empty">
            <div className="empty-icon">♡</div>
            <div className="empty-title">
              {type ? '该类型下还没有收藏' : '还没有收藏任何内容'}
            </div>
            <p className="text-sm mb-12">在展品、传承人或展览详情页点击「收藏」即可加入</p>
            <Link href="/items" className="btn btn-primary btn-sm">
              浏览展品
            </Link>
          </div>
        ) : (
          <div className={styles.list}>
            {data.records.map((fav) => {
              const tag = TYPE_TAG[fav.type] || TYPE_TAG.ITEM;
              const url = detailUrl(fav.type, fav.targetId);
              return (
                <div
                  key={fav.id}
                  className={`${styles.card} ${!fav.available ? styles.cardDisabled : ''}`}
                >
                  <div className={`${styles.typeTag} ${tag.cls}`}>{tag.char}</div>
                  <div className={styles.cardBody}>
                    <div className={styles.cardTitleRow}>
                      <span className="badge badge-gold">{fav.typeLabel}</span>
                      {fav.available ? (
                        <Link href={url} className={styles.cardTitle}>
                          {fav.name}
                        </Link>
                      ) : (
                        <span className={styles.cardTitle}>{fav.name}</span>
                      )}
                      {!fav.available && <span className="badge badge-gray">已失效</span>}
                    </div>
                    <div className={styles.cardMeta}>
                      <span>收藏于 {formatDateTime(fav.createdAt)}</span>
                    </div>
                  </div>
                  <div className={styles.cardActions}>
                    {fav.available && (
                      <Link href={url} className="btn btn-outline btn-sm">
                        查看
                      </Link>
                    )}
                    <button
                      className="btn btn-danger-outline btn-sm"
                      onClick={() => handleRemove(fav)}
                      disabled={removingId === fav.id}
                    >
                      {removingId === fav.id ? '处理中…' : '取消收藏'}
                    </button>
                  </div>
                </div>
              );
            })}
          </div>
        )}

        <Pagination page={page} size={PAGE_SIZE} total={data.total} onChange={setPage} />
      </div>
    </div>
  );
}
