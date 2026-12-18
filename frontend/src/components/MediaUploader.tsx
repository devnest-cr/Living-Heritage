'use client';

import { useRef, useState } from 'react';
import { MediaView } from '@/lib/types';
import { formatFileSize } from '@/lib/utils';
import { uploadMediaFile, UploadProgress } from '@/services/media';
import { toast } from '@/components/Toast';
import styles from './MediaUploader.module.css';

interface QueueItem {
  id: number;
  name: string;
  size: number;
  percent: number;
  stage: UploadProgress['stage'];
  message?: string;
  media?: MediaView;
}

interface Props {
  onUploaded?: (media: MediaView) => void;
  compact?: boolean;
}

const ACCEPT =
  '.jpg,.jpeg,.png,.gif,.webp,.mp3,.m4a,.ogg,.wav,.mp4,.webm';

const STAGE_TEXT: Record<UploadProgress['stage'], string> = {
  hashing: '计算校验值',
  checking: '秒传检测',
  uploading: '上传分片',
  merging: '合并文件',
  done: '上传完成',
  error: '上传失败',
};

let queueSeed = 0;

export default function MediaUploader({ onUploaded, compact }: Props) {
  const inputRef = useRef<HTMLInputElement>(null);
  const [queue, setQueue] = useState<QueueItem[]>([]);
  const [dragging, setDragging] = useState(false);
  const busyRef = useRef(false);

  const patch = (id: number, data: Partial<QueueItem>) => {
    setQueue((prev) => prev.map((item) => (item.id === id ? { ...item, ...data } : item)));
  };

  const handleFiles = async (fileList: FileList | File[]) => {
    const files = Array.from(fileList);
    if (files.length === 0) return;
    if (busyRef.current) {
      toast.info('请等待当前文件上传完成');
      return;
    }
    busyRef.current = true;
    for (const file of files) {
      const id = ++queueSeed;
      setQueue((prev) => [
        { id, name: file.name, size: file.size, percent: 0, stage: 'hashing' },
        ...prev.slice(0, 5),
      ]);
      try {
        const media = await uploadMediaFile(file, (p) => {
          patch(id, {
            percent: p.percent,
            stage: p.stage,
            message: p.stage === 'error' ? p.message : undefined,
          });
        });
        patch(id, { percent: 100, stage: 'done', media });
        toast.success(`「${file.name}」上传成功${media.refCount > 0 ? '' : ''}`);
        onUploaded?.(media);
      } catch (err) {
        const message = err instanceof Error ? err.message : '上传失败';
        patch(id, { stage: 'error', message });
        toast.error(`${file.name}：${message}`);
      }
    }
    busyRef.current = false;
  };

  return (
    <div className={styles.wrap}>
      <div
        className={`${styles.dropzone} ${dragging ? styles.dragging : ''} ${
          compact ? styles.compact : ''
        }`}
        onClick={() => inputRef.current?.click()}
        onDragOver={(e) => {
          e.preventDefault();
          setDragging(true);
        }}
        onDragLeave={() => setDragging(false)}
        onDrop={(e) => {
          e.preventDefault();
          setDragging(false);
          if (e.dataTransfer.files?.length) handleFiles(e.dataTransfer.files);
        }}
        role="button"
        tabIndex={0}
      >
        <div className={styles.dropIcon}>↑</div>
        <div className={styles.dropTitle}>点击选择文件，或将文件拖拽到此处</div>
        <div className={styles.dropHint}>
          支持图片 jpg/png/gif/webp（≤20MB）、音频 mp3/m4a/ogg/wav（≤200MB）、视频 mp4/webm（≤2GB）
          <br />
          大文件自动分片上传，支持秒传与断点续传
        </div>
        <input
          ref={inputRef}
          type="file"
          accept={ACCEPT}
          multiple
          hidden
          onChange={(e) => {
            if (e.target.files?.length) handleFiles(e.target.files);
            e.target.value = '';
          }}
        />
      </div>

      {queue.length > 0 && (
        <ul className={styles.queue}>
          {queue.map((item) => (
            <li key={item.id} className={styles.item}>
              <div className={styles.itemHead}>
                <span className={styles.itemName} title={item.name}>
                  {item.name}
                </span>
                <span className={styles.itemSize}>{formatFileSize(item.size)}</span>
                <span
                  className={`${styles.stage} ${
                    item.stage === 'done'
                      ? styles.stageDone
                      : item.stage === 'error'
                        ? styles.stageError
                        : ''
                  }`}
                >
                  {STAGE_TEXT[item.stage]}
                  {item.stage === 'uploading' && ` ${item.percent}%`}
                </span>
              </div>
              {item.stage !== 'error' && (
                <div className={styles.bar}>
                  <div
                    className={`${styles.barFill} ${item.stage === 'done' ? styles.barDone : ''}`}
                    style={{ width: `${item.percent}%` }}
                  />
                </div>
              )}
              {item.stage === 'error' && <div className={styles.errorText}>{item.message}</div>}
            </li>
          ))}
        </ul>
      )}
    </div>
  );
}
