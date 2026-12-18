'use client';

import { useCallback, useEffect, useState } from 'react';
import Modal from '@/components/Modal';
import { ItemCardView, PageResult } from '@/lib/types';
import { levelBadgeClass } from '@/lib/utils';
import { getItems } from '@/services/content';
import styles from './ItemPickerModal.module.css';

interface Props {
  open: boolean;
  onClose: () => void;
  onPick: (item: ItemCardView) => void;
  excludeIds?: number[];
  title?: string;
}

export default function ItemPickerModal({
  open,
  onClose,
  onPick,
  excludeIds = [],
  title = '选择展品',
}: Props) {
  const [keyword, setKeyword] = useState('');
  const [page, setPage] = useState(1);
  const [data, setData] = useState<PageResult<ItemCardView>>({
    records: [],
    total: 0,
    page: 1,
    size: 8,
  });
  const [loading, setLoading] = useState(false);

  const load = useCallback(async () => {
    setLoading(true);
    try {
      const res = await getItems({ keyword: keyword.trim() || undefined, page, size: 8 });
      setData(res);
    } catch {
      setData({ records: [], total: 0, page: 1, size: 8 });
    } finally {
      setLoading(false);
    }
  }, [keyword, page]);

  useEffect(() => {
    queueMicrotask(() => {
      if (open) void load();
    });
  }, [open, load]);

  useEffect(() => {
    queueMicrotask(() => {
      if (open) {
        setKeyword('');
        setPage(1);
      }
    });
  }, [open]);

  const totalPages = Math.max(1, Math.ceil(data.total / data.size));

  return (
    <Modal open={open} onClose={onClose} title={title} width={620}>
      <div className="flex mb-12">
        <input
          className="input"
          placeholder="搜索已发布的展品名称…"
          value={keyword}
          onChange={(e) => {
            setKeyword(e.target.value);
            setPage(1);
          }}
        />
      </div>

      {loading ? (
        <div className="loading-block">
          <span className="spinner" />
          搜索中…
        </div>
      ) : data.records.length === 0 ? (
        <div className={styles.empty}>没有找到已发布的展品</div>
      ) : (
        <ul className={styles.list}>
          {data.records.map((item) => {
            const picked = excludeIds.includes(item.id);
            return (
              <li key={item.id} className={styles.row}>
                <div className={styles.info}>
                  <div className={styles.name}>
                    {item.name}
                    {item.levelLabel && (
                      <span className={`badge ${levelBadgeClass(item.level)}`}>
                        {item.levelLabel}
                      </span>
                    )}
                  </div>
                  <div className={styles.meta}>
                    {item.categoryName || '未分类'}
                    {item.region ? ` · ${item.region}` : ''}
                  </div>
                </div>
                <button
                  className={`btn btn-sm ${picked ? 'btn-outline' : 'btn-primary'}`}
                  disabled={picked}
                  onClick={() => {
                    onPick(item);
                    onClose();
                  }}
                >
                  {picked ? '已添加' : '添加'}
                </button>
              </li>
            );
          })}
        </ul>
      )}

      {totalPages > 1 && (
        <div className={styles.pager}>
          <button
            className="btn btn-outline btn-sm"
            disabled={page <= 1}
            onClick={() => setPage((p) => p - 1)}
          >
            上一页
          </button>
          <span className="text-sm text-muted">
            {page} / {totalPages}
          </span>
          <button
            className="btn btn-outline btn-sm"
            disabled={page >= totalPages}
            onClick={() => setPage((p) => p + 1)}
          >
            下一页
          </button>
        </div>
      )}
      <div className="hint" style={{ marginTop: 10 }}>
        <span>仅可选择已发布的展品；新加入的展品必须处于已发布状态。</span>
      </div>
    </Modal>
  );
}
