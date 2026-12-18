'use client';

import Link from 'next/link';
import { useCallback, useEffect, useState } from 'react';
import { getCurrentUser, isLoggedIn } from '@/lib/auth';
import { CommentView, ContentType, PageResult } from '@/lib/types';
import { formatDateTime } from '@/lib/utils';
import { deleteComment, getComments, postComment } from '@/services/personal';
import { confirmDialog } from '@/components/Confirm';
import Pagination from '@/components/Pagination';
import { toast } from '@/components/Toast';
import styles from './Comments.module.css';

interface Props {
  type: ContentType;
  targetId: number;
}

const PAGE_SIZE = 10;

export default function Comments({ type, targetId }: Props) {
  const [data, setData] = useState<PageResult<CommentView>>({
    records: [],
    total: 0,
    page: 1,
    size: PAGE_SIZE,
  });
  const [page, setPage] = useState(1);
  const [loading, setLoading] = useState(true);
  const [content, setContent] = useState('');
  const [posting, setPosting] = useState(false);
  const [error, setError] = useState('');
  const [userId, setUserId] = useState<number | null>(null);
  const [logged, setLogged] = useState(false);
  const [redirect, setRedirect] = useState('/');

  useEffect(() => {
    queueMicrotask(() => {
      const user = getCurrentUser();
      setUserId(user?.id ?? null);
      setLogged(isLoggedIn());
      setRedirect(encodeURIComponent(window.location.pathname));
    });
  }, []);

  const load = useCallback(async () => {
    setLoading(true);
    try {
      const res = await getComments({ type, targetId, page, size: PAGE_SIZE });
      setData(res);
    } catch (err) {
      toast.error(err instanceof Error ? err.message : '评论加载失败');
    } finally {
      setLoading(false);
    }
  }, [type, targetId, page]);

  useEffect(() => {
    queueMicrotask(() => {
      void load();
    });
  }, [load]);

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    const text = content.trim();
    if (!text) {
      setError('请输入评论内容');
      return;
    }
    if (text.length > 500) {
      setError('评论最多 500 字');
      return;
    }
    setPosting(true);
    setError('');
    try {
      await postComment({ type, targetId, content: text });
      setContent('');
      toast.success('评论发表成功');
      if (page !== 1) {
        setPage(1);
      } else {
        load();
      }
    } catch (err) {
      setError(err instanceof Error ? err.message : '发表失败');
    } finally {
      setPosting(false);
    }
  };

  const handleDelete = async (id: number) => {
    if (!(await confirmDialog({ title: '删除评论', message: '确定删除这条评论吗？', confirmText: '删除', danger: true }))) return;
    try {
      await deleteComment(id);
      toast.success('评论已删除');
      if (data.records.length === 1 && page > 1) {
        setPage(page - 1);
      } else {
        load();
      }
    } catch (err) {
      toast.error(err instanceof Error ? err.message : '删除失败');
    }
  };

  return (
    <section className={styles.wrap}>
      <div className={styles.head}>
        <h2 className={styles.title}>
          评论 <span className={styles.count}>{data.total}</span>
        </h2>
      </div>

      {logged ? (
        <form className={styles.form} onSubmit={handleSubmit}>
          <textarea
            className={`textarea ${styles.textarea}`}
            placeholder="写下您的参观感受或对展品的了解…"
            value={content}
            maxLength={500}
            onChange={(e) => setContent(e.target.value)}
          />
          <div className={styles.formFoot}>
            <span className={styles.counter}>{content.length} / 500</span>
            {error && <span className={styles.error}>{error}</span>}
            <button className="btn btn-primary btn-sm" disabled={posting}>
              {posting ? '发表中…' : '发表评论'}
            </button>
          </div>
        </form>
      ) : (
        <div className={styles.loginHint}>
          <Link href={`/login?redirect=${redirect}`}>登录</Link>
          后即可发表评论，与更多人分享你的感受。
        </div>
      )}

      {loading ? (
        <div className="loading-block">
          <span className="spinner" />
          评论加载中…
        </div>
      ) : data.records.length === 0 ? (
        <div className={styles.empty}>还没有评论，来留下第一条吧</div>
      ) : (
        <ul className={styles.list}>
          {data.records.map((c) => (
            <li key={c.id} className={styles.item}>
              <div className={styles.avatar}>{Array.from(c.nickname || '访')[0]}</div>
              <div className={styles.body}>
                <div className={styles.meta}>
                  <span className={styles.name}>{c.nickname || '访客'}</span>
                  <span className={styles.time}>{formatDateTime(c.createdAt)}</span>
                  {logged && userId === c.userId && (
                    <button className={styles.delete} onClick={() => handleDelete(c.id)}>
                      删除
                    </button>
                  )}
                </div>
                <p className={styles.text}>{c.content}</p>
              </div>
            </li>
          ))}
        </ul>
      )}

      {data.total > PAGE_SIZE && (
        <Pagination page={page} size={PAGE_SIZE} total={data.total} onChange={setPage} />
      )}
    </section>
  );
}
