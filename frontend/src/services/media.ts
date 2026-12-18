import { del, get, post, upload } from '../lib/api';
import { computeFileMd5 } from '../lib/md5';
import { MediaCheckView, MediaKind, MediaView, PageResult } from '../lib/types';

export function checkMedia(params: {
  md5: string;
  filename: string;
  size: number;
}): Promise<MediaCheckView> {
  return get('/media/check', { ...params });
}

export function uploadChunk(md5: string, index: number, blob: Blob): Promise<void> {
  const form = new FormData();
  form.append('md5', md5);
  form.append('index', String(index));
  form.append('file', blob, `${index}.part`);
  return upload('/media/chunk', form);
}

export function mergeMedia(data: {
  md5: string;
  filename: string;
  size: number;
}): Promise<MediaView> {
  return post('/media/merge', data);
}

export function getMediaList(params: {
  kind?: MediaKind | '';
  keyword?: string;
  page?: number;
  size?: number;
} = {}): Promise<PageResult<MediaView>> {
  return get('/media', { ...params });
}

export function getMedia(id: number): Promise<MediaView> {
  return get(`/media/${id}`);
}

export function deleteMedia(id: number): Promise<void> {
  return del(`/media/${id}`);
}

export interface UploadProgress {
  file: File;
  md5?: string;
  /** 0-100 */
  percent: number;
  stage: 'hashing' | 'checking' | 'uploading' | 'merging' | 'done' | 'error';
  message?: string;
  media?: MediaView;
}

/**
 * 完整分片上传流程：MD5 → check（秒传）→ 跳过已传分片 → merge
 */
export async function uploadMediaFile(
  file: File,
  onProgress?: (progress: UploadProgress) => void
): Promise<MediaView> {
  const report = (percent: number, stage: UploadProgress['stage'], extra?: Partial<UploadProgress>) => {
    onProgress?.({ file, percent, stage, ...extra });
  };

  report(0, 'hashing');
  const md5 = await computeFileMd5(file, (ratio) => report(Math.round(ratio * 15), 'hashing'));

  report(16, 'checking', { md5 });
  const check = await checkMedia({ md5, filename: file.name, size: file.size });
  if (check.exists && check.media) {
    report(100, 'done', { md5, media: check.media });
    return check.media;
  }

  const chunkSize = check.chunkSize || 5 * 1024 * 1024;
  const totalChunks = check.totalChunks || Math.max(1, Math.ceil(file.size / chunkSize));
  const uploaded = new Set(check.uploadedChunks || []);
  const pending: number[] = [];
  for (let i = 0; i < totalChunks; i++) {
    if (!uploaded.has(i)) pending.push(i);
  }

  let done = 0;
  const base = 18;
  const span = 76;
  for (const index of pending) {
    const start = index * chunkSize;
    const blob = file.slice(start, Math.min(start + chunkSize, file.size));
    report(Math.round(base + (done / totalChunks) * span), 'uploading', { md5 });
    await uploadChunk(md5, index, blob);
    done++;
  }

  report(96, 'merging', { md5 });
  const media = await mergeMedia({ md5, filename: file.name, size: file.size });
  report(100, 'done', { md5, media });
  return media;
}
