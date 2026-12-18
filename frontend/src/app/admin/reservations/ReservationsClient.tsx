'use client';

import { useCallback, useEffect, useState } from 'react';
import Pagination from '@/components/Pagination';
import { toast } from '@/components/Toast';
import {
  AdminReservationView,
  PageResult,
  ReservationStatus,
} from '@/lib/types';
import {
  RESERVATION_STATUS_LABELS,
  formatDateTime,
  formatTime,
} from '@/lib/utils';
import {
  getAdminReservations,
  verifyReservation,
} from '@/services/admin';
import styles from '../admin.module.css';
import local from './reservations.module.css';

const PAGE_SIZE = 20;

const STATUS_OPTIONS: ReservationStatus[] = ['BOOKED', 'VERIFIED', 'CANCELLED'];

export default function AdminReservationsPage() {
  const [date, setDate] = useState('');
  const [status, setStatus] = useState<ReservationStatus | ''>('');
  const [keywordDraft, setKeywordDraft] = useState('');
  const [keyword, setKeyword] = useState('');
  const [page, setPage] = useState(1);
  const [data, setData] = useState<PageResult<AdminReservationView>>({
    records: [],
    total: 0,
    page: 1,
    size: PAGE_SIZE,
  });
  const [loading, setLoading] = useState(true);

  // 核销
  const [code, setCode] = useState('');
  const [verifying, setVerifying] = useState(false);
  const [verifyError, setVerifyError] = useState('');
  const [verified, setVerified] = useState<AdminReservationView | null>(null);

  const load = useCallback(async () => {
    setLoading(true);
    try {
      const res = await getAdminReservations({
        date: date || undefined,
        status: status || undefined,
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
  }, [date, status, keyword, page]);

  useEffect(() => {
    queueMicrotask(() => {
      void load();
    });
  }, [load]);

  const handleVerify = async (e: React.FormEvent) => {
    e.preventDefault();
    setVerifyError('');
    setVerified(null);
    const trimmed = code.trim();
    if (!trimmed) {
      setVerifyError('请输入预约码');
      return;
    }
    if (trimmed.length > 16) {
      setVerifyError('预约码最多 16 个字符');
      return;
    }
    setVerifying(true);
    try {
      const res = await verifyReservation(trimmed);
      setVerified(res);
      setCode('');
      toast.success('核销成功');
      load();
    } catch (err) {
      const message = err instanceof Error ? err.message : '核销失败';
      setVerifyError(message);
      toast.error(message);
    } finally {
      setVerifying(false);
    }
  };

  return (
    <div>
      <div className={styles.head}>
        <div>
          <h1 className={styles.title}>预约核销</h1>
          <div className={styles.subtitle}>
            输入或扫描用户预约码完成入馆核销，并查询各时段预约记录
          </div>
        </div>
      </div>

      {/* 核销面板 */}
      <div className={local.verifyPanel}>
        <div className={local.verifyLeft}>
          <h2 className={styles.panelTitle}>入馆核销</h2>
          <p className="text-sm text-muted mt-8">
            预约码不区分大小写，可包含空格或连字符，最多 16 个字符。核销仅对「已预约」且未过期的预约生效。
          </p>
          <form className={local.verifyForm} onSubmit={handleVerify}>
            <input
              className="input"
              style={{ fontSize: 18, letterSpacing: '0.12em', fontFamily: 'monospace' }}
              placeholder="请输入预约码"
              maxLength={16}
              value={code}
              onChange={(e) => setCode(e.target.value.toUpperCase())}
            />
            <button className="btn btn-primary" disabled={verifying}>
              {verifying ? '核销中…' : '核销'}
            </button>
          </form>
          {verifyError && <div className="alert alert-error mt-12">{verifyError}</div>}
        </div>

        <div className={local.verifyRight}>
          {verified ? (
            <div className={local.verifyResult}>
              <div className="flex" style={{ gap: 8, flexWrap: 'wrap' }}>
                <span className="badge badge-verified">核销成功</span>
                <span className={local.verifyCode}>{verified.code}</span>
              </div>
              <div className={local.verifyInfo}>
                <div>
                  <strong>
                    {verified.visitDate} · {formatTime(verified.startTime)} –{' '}
                    {formatTime(verified.endTime)}
                  </strong>
                </div>
                <div>
                  联系人：{verified.contactName}（{verified.contactPhone}） · 参观人数{' '}
                  {verified.visitors} 人
                </div>
                <div>
                  用户：{verified.userNickname || '—'} · 核销人：
                  {verified.verifiedByName || '—'} ·{' '}
                  {formatDateTime(verified.verifiedAt)}
                </div>
              </div>
            </div>
          ) : (
            <div className={local.verifyPlaceholder}>
              <div className={local.verifyIcon}>✓</div>
              <span>核销结果将显示在这里</span>
            </div>
          )}
        </div>
      </div>

      <div className={styles.filters}>
        <label className="text-sm text-muted">参观日期</label>
        <input
          className="input"
          type="date"
          value={date}
          onChange={(e) => {
            setDate(e.target.value);
            setPage(1);
          }}
        />
        <select
          className="select"
          value={status}
          onChange={(e) => {
            setStatus(e.target.value as ReservationStatus | '');
            setPage(1);
          }}
        >
          <option value="">全部状态</option>
          {STATUS_OPTIONS.map((s) => (
            <option key={s} value={s}>
              {RESERVATION_STATUS_LABELS[s]}
            </option>
          ))}
        </select>
        <input
          className={`input ${styles.search}`}
          placeholder="搜索预约码、联系人、手机号或用户…"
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
        {(date || status || keyword) && (
          <button
            className="btn btn-ghost btn-sm"
            onClick={() => {
              setDate('');
              setStatus('');
              setKeywordDraft('');
              setKeyword('');
              setPage(1);
            }}
          >
            重置
          </button>
        )}
        <span className={styles.spacer} />
        <span className="text-sm text-muted">共 {data.total} 条预约</span>
      </div>

      {loading ? (
        <div className="loading-block">
          <span className="spinner" />
          预约记录加载中…
        </div>
      ) : data.records.length === 0 ? (
        <div className="empty">
          <div className="empty-icon">◷</div>
          <div className="empty-title">暂无预约记录</div>
        </div>
      ) : (
        <div className="table-wrap">
          <table className="data-table" style={{ minWidth: 960 }}>
            <thead>
              <tr>
                <th>预约码</th>
                <th>参观时段</th>
                <th>人数</th>
                <th>联系人</th>
                <th>预约用户</th>
                <th>状态</th>
                <th>下单 / 核销</th>
              </tr>
            </thead>
            <tbody>
              {data.records.map((r) => (
                <tr key={r.id}>
                  <td>
                    <span className={local.codeText}>{r.code}</span>
                  </td>
                  <td>
                    <div style={{ fontWeight: 600 }}>{r.visitDate}</div>
                    <div className="text-sm text-muted">
                      {formatTime(r.startTime)} – {formatTime(r.endTime)}
                    </div>
                  </td>
                  <td>{r.visitors} 人</td>
                  <td>
                    <div>{r.contactName}</div>
                    <div className="text-xs text-muted">{r.contactPhone}</div>
                  </td>
                  <td>
                    <div>{r.userNickname || '—'}</div>
                    <div className="text-xs text-muted">UID #{r.userId}</div>
                  </td>
                  <td>
                    <div className="flex flex-wrap" style={{ gap: 6 }}>
                      <span className={`badge badge-${r.status.toLowerCase()}`}>
                        {r.statusLabel}
                      </span>
                      {r.expired && <span className="badge badge-gray">未到场</span>}
                    </div>
                  </td>
                  <td className="text-sm text-muted">
                    <div>下单 {formatDateTime(r.createdAt)}</div>
                    {r.verifiedAt && (
                      <div>
                        核销 {formatDateTime(r.verifiedAt)}
                        {r.verifiedByName ? ` · ${r.verifiedByName}` : ''}
                      </div>
                    )}
                    {r.cancelledAt && <div>取消 {formatDateTime(r.cancelledAt)}</div>}
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}

      <Pagination page={page} size={PAGE_SIZE} total={data.total} onChange={setPage} />
    </div>
  );
}
