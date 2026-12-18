'use client';

import { useCallback, useEffect, useState } from 'react';
import { confirmDialog } from '@/components/Confirm';
import Modal from '@/components/Modal';
import MediaUploader from '@/components/MediaUploader';
import Pagination from '@/components/Pagination';
import { toast } from '@/components/Toast';
import { MediaKind, MediaView, PageResult } from '@/lib/types';
import {
  MEDIA_KIND_LABELS,
  MEDIA_KIND_OPTIONS,
  formatDateTime,
  formatFileSize,
} from '@/lib/utils';
import { deleteMedia, getMediaList } from '@/services/media';
import styles from '../admin.module.css';
import mediaStyles from './media.module.css';

const PAGE_SIZE = 12;

export default function AdminMediaPage() {
  const [showUpload, setShowUpload] = useState(false);
  const [kind, setKind] = useState<MediaKind | ''>('');
  const [keywordDraft, setKeywordDraft] = useState('');
  const [keyword, setKeyword] = useState('');
  const [page, setPage] = useState(1);
  const [data, setData] = useState<PageResult<MediaView>>({
    records: [],
    total: 0,
    page: 1,
    size: PAGE_SIZE,
  });
  const [loading, setLoading] = useState(true);
  const [preview, setPreview] = useState<MediaView | null>(null);
  const [deletingId, setDeletingId] = useState<number | null>(null);

  const load = useCallback(async () => {
    setLoading(true);
    try {
      const res = await getMediaList({
        kind: kind || undefined,
        keyword: keyword || undefined,
        page,
        size: PAGE_SIZE,
      });
      setData(res);
    } catch (err) {
      toast.error(err instanceof Error ? err.message : '加载失败');
    } finally {
      setLoading(false);
    }
  }, [kind, keyword, page]);

  useEffect(() => {
    queueMicrotask(() => {
      void load();
    });
  }, [load]);

  const handleDelete = async (media: MediaView) => {
    if (media.refCount > 0) {
      toast.error('该文件正被内容引用，无法删除');
      return;
    }
    if (!(await confirmDialog({ title: '删除文件', message: `确定删除文件「${media.originalName}」吗？删除后不可恢复。`, confirmText: '删除', danger: true }))) return;
    setDeletingId(media.id);
    try {
      await deleteMedia(media.id);
      toast.success('已删除');
      if (data.records.length === 1 && page > 1) setPage(page - 1);
      else load();
    } catch (err) {
      toast.error(err instanceof Error ? err.message : '删除失败');
    } finally {
      setDeletingId(null);
    }
  };

  const copyUrl = async (media: MediaView) => {
    const fullUrl = `${window.location.origin}${media.url}`;
    try {
      await navigator.clipboard.writeText(fullUrl);
      toast.success('媒体地址已复制');
    } catch {
      toast.info(fullUrl);
    }
  };

  return (
    <div>
      <div className={styles.head}>
        <div>
          <h1 className={styles.title}>媒体库</h1>
          <div className={styles.subtitle}>
            上传与管理图片、音频、视频；上传采用分片续传，合并前校验 MD5 与文件签名
          </div>
        </div>
        <div className={styles.actions}>
          <button
            className={`btn btn-sm ${showUpload ? 'btn-outline' : 'btn-primary'}`}
            onClick={() => setShowUpload((v) => !v)}
          >
            {showUpload ? '收起上传' : '＋ 上传文件'}
          </button>
        </div>
      </div>

      {showUpload && (
        <div className={styles.panel}>
          <div className={styles.panelHead}>
            <h2 className={styles.panelTitle}>上传新文件</h2>
            <span className={styles.panelMeta}>上传完成后自动刷新媒体库</span>
          </div>
          <MediaUploader
            onUploaded={() => {
              if (page !== 1) setPage(1);
              else load();
            }}
          />
        </div>
      )}

      <div className={styles.filters}>
        <div className="pill-group">
          <button
            className={`pill ${kind === '' ? 'pill-active' : ''}`}
            onClick={() => {
              setKind('');
              setPage(1);
            }}
          >
            全部
          </button>
          {MEDIA_KIND_OPTIONS.map((k) => (
            <button
              key={k}
              className={`pill ${kind === k ? 'pill-active' : ''}`}
              onClick={() => {
                setKind(k);
                setPage(1);
              }}
            >
              {MEDIA_KIND_LABELS[k]}
            </button>
          ))}
        </div>
        <input
          className={`input ${styles.search}`}
          placeholder="搜索文件名…"
          value={keywordDraft}
          onChange={(e) => setKeywordDraft(e.target.value)}
          onKeyDown={(e) => {
            if (e.key === 'Enter') {
              setKeyword(keywordDraft.trim());
              setPage(1);
            }
          }}
        />
        <button
          className="btn btn-secondary btn-sm"
          onClick={() => {
            setKeyword(keywordDraft.trim());
            setPage(1);
          }}
        >
          搜索
        </button>
        {(keyword || kind) && (
          <button
            className="btn btn-ghost btn-sm"
            onClick={() => {
              setKeywordDraft('');
              setKeyword('');
              setKind('');
              setPage(1);
            }}
          >
            重置
          </button>
        )}
        <span className={styles.spacer} />
        <span className="text-sm text-muted">共 {data.total} 个文件</span>
      </div>

      {loading ? (
        <div className="loading-block">
          <span className="spinner" />
          媒体加载中…
        </div>
      ) : data.records.length === 0 ? (
        <div className="empty">
          <div className="empty-icon">▣</div>
          <div className="empty-title">媒体库暂无文件</div>
          <p className="text-sm mb-12">点击右上角「上传文件」上传图片、音频或视频</p>
          <button className="btn btn-primary btn-sm" onClick={() => setShowUpload(true)}>
            ＋ 上传文件
          </button>
        </div>
      ) : (
        <div className={mediaStyles.grid}>
          {data.records.map((media) => (
            <div key={media.id} className={mediaStyles.card}>
              <button
                className={mediaStyles.preview}
                onClick={() => setPreview(media)}
                title="点击预览"
              >
                {media.kind === 'IMAGE' ? (
                  // eslint-disable-next-line @next/next/no-img-element
                  <img src={media.thumbnailUrl || media.url} alt={media.originalName} />
                ) : (
                  <span className={mediaStyles.kindIcon}>
                    {media.kind === 'VIDEO' ? '▶' : '♪'}
                  </span>
                )}
                <span className={mediaStyles.kindTag}>
                  {MEDIA_KIND_LABELS[media.kind] || media.kindLabel}
                </span>
                {media.refCount > 0 && (
                  <span className={mediaStyles.refTag}>引用 ×{media.refCount}</span>
                )}
              </button>
              <div className={mediaStyles.body}>
                <div className={mediaStyles.name} title={media.originalName}>
                  {media.originalName}
                </div>
                <div className={mediaStyles.meta}>
                  {formatFileSize(media.size)}
                  {media.width && media.height ? ` · ${media.width}×${media.height}` : ''}
                </div>
                <div className={mediaStyles.meta}>
                  {media.uploaderName || '未知上传人'} · {formatDateTime(media.createdAt)}
                </div>
                <div className={mediaStyles.actions}>
                  <button
                    className="btn btn-outline btn-sm"
                    onClick={() => setPreview(media)}
                  >
                    预览
                  </button>
                  <button className="btn btn-outline btn-sm" onClick={() => copyUrl(media)}>
                    复制地址
                  </button>
                  <button
                    className="btn btn-danger-outline btn-sm"
                    disabled={media.refCount > 0 || deletingId === media.id}
                    title={media.refCount > 0 ? '正被内容引用，无法删除' : '删除文件'}
                    onClick={() => handleDelete(media)}
                  >
                    {deletingId === media.id ? '删除中…' : '删除'}
                  </button>
                </div>
              </div>
            </div>
          ))}
        </div>
      )}

      <Pagination page={page} size={PAGE_SIZE} total={data.total} onChange={setPage} />

      <Modal
        open={!!preview}
        onClose={() => setPreview(null)}
        title={preview?.originalName || '媒体预览'}
        width={720}
      >
        {preview && (
          <div>
            <div className={mediaStyles.previewBox}>
              {preview.kind === 'IMAGE' && (
                // eslint-disable-next-line @next/next/no-img-element
                <img src={preview.url} alt={preview.originalName} />
              )}
              {preview.kind === 'VIDEO' && (
                <video src={preview.url} controls style={{ width: '100%', borderRadius: 10 }} />
              )}
              {preview.kind === 'AUDIO' && (
                <div style={{ padding: 24 }}>
                  <div className={mediaStyles.audioIcon}>♪</div>
                  <audio src={preview.url} controls style={{ width: '100%' }} />
                </div>
              )}
            </div>
            <div className={styles.metaRow}>
              <span className={styles.metaLabel}>类型</span>
              <span className={styles.metaValue}>
                {preview.kindLabel}（{preview.contentType}）
              </span>
            </div>
            <div className={styles.metaRow}>
              <span className={styles.metaLabel}>大小</span>
              <span className={styles.metaValue}>{formatFileSize(preview.size)}</span>
            </div>
            {preview.width && preview.height && (
              <div className={styles.metaRow}>
                <span className={styles.metaLabel}>尺寸</span>
                <span className={styles.metaValue}>
                  {preview.width} × {preview.height}
                </span>
              </div>
            )}
            <div className={styles.metaRow}>
              <span className={styles.metaLabel}>引用次数</span>
              <span className={styles.metaValue}>{preview.refCount}</span>
            </div>
            <div className={styles.metaRow}>
              <span className={styles.metaLabel}>上传人</span>
              <span className={styles.metaValue}>{preview.uploaderName || '—'}</span>
            </div>
            <div className={styles.metaRow}>
              <span className={styles.metaLabel}>上传时间</span>
              <span className={styles.metaValue}>{formatDateTime(preview.createdAt)}</span>
            </div>
            <div className={styles.metaRow}>
              <span className={styles.metaLabel}>访问地址</span>
              <span className={`${styles.metaValue} font-mono`} style={{ fontSize: 12 }}>
                {preview.url}
              </span>
            </div>
          </div>
        )}
      </Modal>
    </div>
  );
}
