'use client';

import { useCallback, useEffect, useState } from 'react';
import Modal from '@/components/Modal';
import MediaUploader from '@/components/MediaUploader';
import { MEDIA_KIND_LABELS, formatDateTime, formatFileSize } from '@/lib/utils';
import { MediaKind, MediaView, PageResult } from '@/lib/types';
import { getMediaList } from '@/services/media';
import styles from './MediaPickerModal.module.css';

interface Props {
  open: boolean;
  onClose: () => void;
  onSelect: (media: MediaView) => void;
  kind?: MediaKind | 'ALL';
}

export default function MediaPickerModal({ open, onClose, onSelect, kind = 'ALL' }: Props) {
  const [tab, setTab] = useState<'library' | 'upload'>('library');
  const [filter, setFilter] = useState<MediaKind | 'ALL'>(kind);
  const [keyword, setKeyword] = useState('');
  const [page, setPage] = useState(1);
  const [data, setData] = useState<PageResult<MediaView>>({
    records: [],
    total: 0,
    page: 1,
    size: 12,
  });
  const [loading, setLoading] = useState(false);

  const load = useCallback(async () => {
    setLoading(true);
    try {
      const res = await getMediaList({
        kind: filter === 'ALL' ? '' : filter,
        keyword: keyword.trim(),
        page,
        size: 12,
      });
      setData(res);
    } catch {
      setData({ records: [], total: 0, page: 1, size: 12 });
    } finally {
      setLoading(false);
    }
  }, [filter, keyword, page]);

  useEffect(() => {
    queueMicrotask(() => {
      if (open && tab === 'library') void load();
    });
  }, [open, tab, load]);

  useEffect(() => {
    queueMicrotask(() => {
      if (open) {
        setFilter(kind);
        setPage(1);
        setKeyword('');
        setTab('library');
      }
    });
  }, [open, kind]);

  const totalPages = Math.max(1, Math.ceil(data.total / data.size));

  return (
    <Modal open={open} onClose={onClose} title="插入媒体" width={880}>
      <div className={styles.tabs}>
        <button
          className={`${styles.tab} ${tab === 'library' ? styles.tabActive : ''}`}
          onClick={() => setTab('library')}
        >
          从媒体库选择
        </button>
        <button
          className={`${styles.tab} ${tab === 'upload' ? styles.tabActive : ''}`}
          onClick={() => setTab('upload')}
        >
          上传新文件
        </button>
      </div>

      {tab === 'library' ? (
        <>
          <div className={styles.filters}>
            <div className={styles.filterPills}>
              {(['ALL', 'IMAGE', 'VIDEO', 'AUDIO'] as const).map((k) => (
                <button
                  key={k}
                  className={`${styles.pill} ${filter === k ? styles.pillActive : ''}`}
                  onClick={() => {
                    setFilter(k);
                    setPage(1);
                  }}
                >
                  {k === 'ALL' ? '全部' : MEDIA_KIND_LABELS[k]}
                </button>
              ))}
            </div>
            <input
              className="input"
              style={{ width: 200 }}
              placeholder="搜索文件名…"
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
              加载媒体库…
            </div>
          ) : data.records.length === 0 ? (
            <div className={styles.empty}>
              媒体库暂无文件，切换到「上传新文件」上传一个吧
            </div>
          ) : (
            <div className={styles.grid}>
              {data.records.map((media) => (
                <button
                  key={media.id}
                  className={styles.card}
                  onClick={() => {
                    onSelect(media);
                    onClose();
                  }}
                  title="点击选择"
                >
                  <div className={styles.preview}>
                    {media.kind === 'IMAGE' ? (
                      // eslint-disable-next-line @next/next/no-img-element
                      <img src={media.thumbnailUrl || media.url} alt={media.originalName} />
                    ) : (
                      <span className={styles.kindIcon}>{media.kind === 'VIDEO' ? '▶' : '♪'}</span>
                    )}
                    <span className={styles.kindTag}>
                      {MEDIA_KIND_LABELS[media.kind] || media.kindLabel}
                    </span>
                  </div>
                  <div className={styles.cardBody}>
                    <div className={styles.cardName}>{media.originalName}</div>
                    <div className={styles.cardMeta}>
                      {formatFileSize(media.size)} · {formatDateTime(media.createdAt)}
                    </div>
                  </div>
                </button>
              ))}
            </div>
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
              <span className={styles.pageInfo}>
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
        </>
      ) : (
        <div>
          <MediaUploader
            onUploaded={(media) => {
              onSelect(media);
              onClose();
            }}
          />
        </div>
      )}
    </Modal>
  );
}
