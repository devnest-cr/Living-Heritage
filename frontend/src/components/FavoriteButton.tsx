'use client';

import { useEffect, useState } from 'react';
import { usePathname, useRouter } from 'next/navigation';
import { isLoggedIn } from '@/lib/auth';
import { ContentType } from '@/lib/types';
import { addFavorite, getFavoriteStatus, removeFavorite } from '@/services/personal';
import { toast } from '@/components/Toast';
import styles from './FavoriteButton.module.css';

interface Props {
  type: ContentType;
  targetId: number;
}

export default function FavoriteButton({ type, targetId }: Props) {
  const router = useRouter();
  const pathname = usePathname() || '/';
  const [favorited, setFavorited] = useState(false);
  const [count, setCount] = useState<number | null>(null);
  const [loading, setLoading] = useState(false);

  useEffect(() => {
    if (!isLoggedIn()) return;
    let cancelled = false;
    getFavoriteStatus(type, targetId)
      .then((res) => {
        if (!cancelled) {
          setFavorited(res.favorited);
          setCount(res.count);
        }
      })
      .catch(() => {
        /* 静默失败，按未收藏显示 */
      });
    return () => {
      cancelled = true;
    };
  }, [type, targetId]);

  const handleClick = async () => {
    if (!isLoggedIn()) {
      router.push('/login?redirect=' + encodeURIComponent(pathname));
      return;
    }
    setLoading(true);
    try {
      const res = favorited
        ? await removeFavorite(type, targetId)
        : await addFavorite(type, targetId);
      setFavorited(res.favorited);
      setCount(res.count);
      toast.success(res.favorited ? '已加入收藏' : '已取消收藏');
    } catch (err) {
      toast.error(err instanceof Error ? err.message : '操作失败');
    } finally {
      setLoading(false);
    }
  };

  return (
    <button
      className={`${styles.btn} ${favorited ? styles.favorited : ''}`}
      onClick={handleClick}
      disabled={loading}
      title={favorited ? '点击取消收藏' : '点击收藏'}
    >
      <span className={styles.icon} aria-hidden>
        {favorited ? '♥' : '♡'}
      </span>
      <span>{favorited ? '已收藏' : '收藏'}</span>
      {count !== null && <span className={styles.count}>{count}</span>}
    </button>
  );
}
