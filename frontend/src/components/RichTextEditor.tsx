'use client';

import { useRef, useState } from 'react';
import MediaPickerModal from '@/components/MediaPickerModal';
import { MediaView } from '@/lib/types';
import styles from './RichTextEditor.module.css';

interface Props {
  value: string;
  onChange: (value: string) => void;
  placeholder?: string;
  minHeight?: number;
}

function mediaSnippet(media: MediaView): string {
  const name = media.originalName.replace(/["<>]/g, '');
  if (media.kind === 'IMAGE') {
    return `<p><img src="${media.url}" alt="${name}" /></p>`;
  }
  if (media.kind === 'VIDEO') {
    return `<p><video src="${media.url}" controls></video></p>`;
  }
  return `<p><audio src="${media.url}" controls></audio></p>`;
}

export default function RichTextEditor({
  value,
  onChange,
  placeholder = '支持 HTML 标签，可插入图片、音频、视频…',
  minHeight = 260,
}: Props) {
  const [mode, setMode] = useState<'edit' | 'preview'>('edit');
  const [pickerOpen, setPickerOpen] = useState(false);
  const textareaRef = useRef<HTMLTextAreaElement>(null);

  const insertMedia = (media: MediaView) => {
    const snippet = mediaSnippet(media);
    const el = textareaRef.current;
    const pos = el ? el.selectionStart : value.length;
    const next = value.slice(0, pos) + snippet + value.slice(pos);
    onChange(next);
    setMode('edit');
    requestAnimationFrame(() => {
      if (el) {
        el.focus();
        const cursor = pos + snippet.length;
        el.setSelectionRange(cursor, cursor);
      }
    });
  };

  return (
    <div className={styles.wrap}>
      <div className={styles.toolbar}>
        <div className={styles.group}>
          <button
            type="button"
            className={`${styles.tool} ${mode === 'edit' ? styles.toolActive : ''}`}
            onClick={() => setMode('edit')}
          >
            编辑 HTML
          </button>
          <button
            type="button"
            className={`${styles.tool} ${mode === 'preview' ? styles.toolActive : ''}`}
            onClick={() => setMode('preview')}
          >
            预览效果
          </button>
        </div>
        <div className={styles.group}>
          <button type="button" className={styles.tool} onClick={() => setPickerOpen(true)}>
            ＋ 插入媒体
          </button>
        </div>
      </div>

      {mode === 'edit' ? (
        <textarea
          ref={textareaRef}
          className={styles.editor}
          style={{ minHeight }}
          value={value}
          placeholder={placeholder}
          onChange={(e) => onChange(e.target.value)}
        />
      ) : (
        <div className={`prose ${styles.preview}`} style={{ minHeight }}>
          {value.trim() ? (
            <div dangerouslySetInnerHTML={{ __html: value }} />
          ) : (
            <span className={styles.previewEmpty}>暂无内容可预览</span>
          )}
        </div>
      )}

      <div className={styles.footHint}>
        提交后后端会做安全过滤：保留常用排版标签及图片/音视频，移除样式、class 与脚本。
      </div>

      <MediaPickerModal
        open={pickerOpen}
        onClose={() => setPickerOpen(false)}
        onSelect={insertMedia}
      />
    </div>
  );
}
