'use client';

import Link from 'next/link';
import { usePathname, useRouter } from 'next/navigation';
import { useCallback, useEffect, useState } from 'react';
import { confirmDialog } from '@/components/Confirm';
import Modal from '@/components/Modal';
import Pagination from '@/components/Pagination';
import { toast } from '@/components/Toast';
import { getCurrentUser, isLoggedIn } from '@/lib/auth';
import {
  PageResult,
  ReservationStatus,
  ReservationView,
  SlotView,
} from '@/lib/types';
import {
  addDaysISO,
  formatDateISO,
  formatDateTime,
  formatTime,
  parseDateTime,
  todayISO,
} from '@/lib/utils';
import {
  bookReservation,
  cancelReservation,
  getMyReservations,
  getSlots,
} from '@/services/personal';
import styles from '../user.module.css';

const PAGE_SIZE = 10;

const STATUS_TABS: { value: ReservationStatus | ''; label: string }[] = [
  { value: '', label: '全部' },
  { value: 'BOOKED', label: '已预约' },
  { value: 'VERIFIED', label: '已核销' },
  { value: 'CANCELLED', label: '已取消' },
];

export default function ReservationsPage() {
  const router = useRouter();
  const pathname = usePathname() || '/reservations';
  const [checked, setChecked] = useState(false);
  const [tab, setTab] = useState<'book' | 'my'>('book');

  // 时段
  const [slots, setSlots] = useState<SlotView[]>([]);
  const [slotsLoading, setSlotsLoading] = useState(true);

  // 我的预约
  const [myData, setMyData] = useState<PageResult<ReservationView>>({
    records: [],
    total: 0,
    page: 1,
    size: PAGE_SIZE,
  });
  const [myStatus, setMyStatus] = useState<ReservationStatus | ''>('');
  const [myPage, setMyPage] = useState(1);
  const [myLoading, setMyLoading] = useState(false);
  const [cancellingId, setCancellingId] = useState<number | null>(null);

  // 预约弹窗
  const [bookingSlot, setBookingSlot] = useState<SlotView | null>(null);
  const [visitors, setVisitors] = useState(1);
  const [contactName, setContactName] = useState('');
  const [contactPhone, setContactPhone] = useState('');
  const [bookingError, setBookingError] = useState('');
  const [booking, setBooking] = useState(false);
  const [successReservation, setSuccessReservation] = useState<ReservationView | null>(null);

  useEffect(() => {
    queueMicrotask(() => {
      if (!isLoggedIn()) {
        router.replace('/login?redirect=' + encodeURIComponent(pathname));
        return;
      }
      setChecked(true);
      const user = getCurrentUser();
      if (user) setContactName(user.nickname || '');
    });
  }, [router, pathname]);

  const loadSlots = useCallback(async () => {
    setSlotsLoading(true);
    try {
      const from = todayISO();
      const to = addDaysISO(from, 13);
      const list = await getSlots({ from, to });
      setSlots(list);
    } catch (err) {
      toast.error(err instanceof Error ? err.message : '时段加载失败');
    } finally {
      setSlotsLoading(false);
    }
  }, []);

  const loadMine = useCallback(async () => {
    setMyLoading(true);
    try {
      const res = await getMyReservations({
        status: myStatus || undefined,
        page: myPage,
        size: PAGE_SIZE,
      });
      setMyData(res);
    } catch (err) {
      toast.error(err instanceof Error ? err.message : '预约记录加载失败');
    } finally {
      setMyLoading(false);
    }
  }, [myStatus, myPage]);

  useEffect(() => {
    queueMicrotask(() => {
      if (!checked) return;
      if (tab === 'book') void loadSlots();
    });
  }, [checked, tab, loadSlots]);

  useEffect(() => {
    queueMicrotask(() => {
      if (!checked) return;
      if (tab === 'my') void loadMine();
    });
  }, [checked, tab, loadMine]);

  const openBooking = (slot: SlotView) => {
    if (!slot.bookable) return;
    setBookingSlot(slot);
    setVisitors(1);
    setContactPhone('');
    setBookingError('');
    const user = getCurrentUser();
    setContactName(user?.nickname || '');
  };

  const submitBooking = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!bookingSlot) return;
    if (visitors < 1 || visitors > 5) {
      setBookingError('每位用户每次最多预约 5 人');
      return;
    }
    if (!contactName.trim()) {
      setBookingError('请填写联系人姓名');
      return;
    }
    if (contactName.trim().length > 20) {
      setBookingError('联系人姓名最多 20 个字符');
      return;
    }
    if (!/^1\d{10}$/.test(contactPhone.trim())) {
      setBookingError('请填写正确的 11 位手机号');
      return;
    }
    setBooking(true);
    setBookingError('');
    try {
      const res = await bookReservation({
        slotId: bookingSlot.id,
        visitors,
        contactName: contactName.trim(),
        contactPhone: contactPhone.trim(),
      });
      setBookingSlot(null);
      setSuccessReservation(res);
      toast.success('预约成功');
      loadSlots();
      if (tab === 'my') loadMine();
    } catch (err) {
      setBookingError(err instanceof Error ? err.message : '预约失败');
    } finally {
      setBooking(false);
    }
  };

  const handleCancel = async (id: number) => {
    if (!(await confirmDialog({ title: '取消预约', message: '确定取消这条预约吗？取消后名额将被释放。', confirmText: '取消预约', danger: true }))) return;
    setCancellingId(id);
    try {
      await cancelReservation(id);
      toast.success('预约已取消');
      loadMine();
      loadSlots();
    } catch (err) {
      toast.error(err instanceof Error ? err.message : '取消失败');
    } finally {
      setCancellingId(null);
    }
  };

  const copyCode = async (code: string) => {
    try {
      await navigator.clipboard.writeText(code);
      toast.success('预约码已复制');
    } catch {
      toast.info(`预约码：${code}`);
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

  const slotDate = (slot: SlotView) => {
    const d = parseDateTime(slot.visitDate);
    const weeks = ['周日', '周一', '周二', '周三', '周四', '周五', '周六'];
    return {
      date: formatDateISO(slot.visitDate),
      week: d ? weeks[d.getDay()] : '',
    };
  };

  return (
    <div className="page">
      <div className="container">
        <div className="page-head">
          <div>
            <h1 className="page-title">预约参观</h1>
            <p className="page-desc">选择参观日期与时段，填写联系人信息后即可预约，入馆时出示预约码核销</p>
          </div>
        </div>

        <div className="tabs">
          <button
            className={`tab ${tab === 'book' ? 'tab-active' : ''}`}
            onClick={() => setTab('book')}
          >
            预约时段
          </button>
          <button
            className={`tab ${tab === 'my' ? 'tab-active' : ''}`}
            onClick={() => setTab('my')}
          >
            我的预约
          </button>
        </div>

        {tab === 'book' ? (
          <>
            <div className={`${styles.tabs}`}>
              <span className="text-sm text-muted">
                开放未来 14 天的可预约时段，每个时段名额有限，约满即止
              </span>
              <button className="btn btn-outline btn-sm" onClick={loadSlots} disabled={slotsLoading}>
                刷新时段
              </button>
            </div>

            {slotsLoading ? (
              <div className="loading-block">
                <span className="spinner" />
                时段加载中…
              </div>
            ) : slots.length === 0 ? (
              <div className="empty">
                <div className="empty-icon">◷</div>
                <div className="empty-title">暂无可预约时段</div>
                <p className="text-sm">馆方暂未开放近期预约，请稍后再来看看</p>
              </div>
            ) : (
              <div className={styles.slotsGrid}>
                {slots.map((slot) => {
                  const d = slotDate(slot);
                  const used = Math.max(0, slot.capacity - slot.remaining);
                  const ratio = slot.capacity > 0 ? (used / slot.capacity) * 100 : 100;
                  return (
                    <div
                      key={slot.id}
                      className={`${styles.slotCard} ${!slot.bookable ? styles.slotClosed : ''}`}
                    >
                      <div className={styles.slotDate}>
                        {d.date} <span className="text-sm text-muted">· {d.week}</span>
                      </div>
                      <div className={styles.slotTime}>
                        {formatTime(slot.startTime)} – {formatTime(slot.endTime)}
                      </div>
                      {slot.note && <div className={styles.slotNote}>{slot.note}</div>}
                      <div className={styles.slotRemain}>
                        <div className={styles.slotRemainText}>
                          <span>
                            剩余名额{' '}
                            <strong className={slot.remaining <= 0 ? 'full' : ''}>
                              {slot.remaining}
                            </strong>{' '}
                            / {slot.capacity}
                          </span>
                          <span>已约 {used}</span>
                        </div>
                        <div className={styles.slotTrack}>
                          <div
                            className={`${styles.slotFill} ${
                              slot.remaining <= 0 ? styles.slotFillFull : ''
                            }`}
                            style={{ width: `${Math.min(100, ratio)}%` }}
                          />
                        </div>
                      </div>
                      <button
                        className={`btn btn-primary btn-sm ${styles.slotBtn}`}
                        disabled={!slot.bookable}
                        onClick={() => openBooking(slot)}
                      >
                        {slot.bookable
                          ? '立即预约'
                          : slot.remaining <= 0
                            ? '名额已满'
                            : '不可预约'}
                      </button>
                    </div>
                  );
                })}
              </div>
            )}
          </>
        ) : (
          <>
            <div className={styles.tabs}>
              <div className="pill-group">
                {STATUS_TABS.map((t) => (
                  <button
                    key={t.value}
                    className={`pill ${myStatus === t.value ? 'pill-active' : ''}`}
                    onClick={() => {
                      setMyStatus(t.value);
                      setMyPage(1);
                    }}
                  >
                    {t.label}
                  </button>
                ))}
              </div>
              <span className="text-sm text-muted">共 {myData.total} 条预约</span>
            </div>

            {myLoading ? (
              <div className="loading-block">
                <span className="spinner" />
                预约记录加载中…
              </div>
            ) : myData.records.length === 0 ? (
              <div className="empty">
                <div className="empty-icon">◷</div>
                <div className="empty-title">暂无预约记录</div>
                <p className="text-sm mb-12">切换到「预约时段」选择合适的时间来馆参观吧</p>
                <button className="btn btn-primary btn-sm" onClick={() => setTab('book')}>
                  去预约
                </button>
              </div>
            ) : (
              <div className={styles.list}>
                {myData.records.map((r) => {
                  const d = parseDateTime(r.visitDate);
                  const weeks = ['周日', '周一', '周二', '周三', '周四', '周五', '周六'];
                  return (
                    <div key={r.id} className={styles.reserveCard}>
                      <div className={styles.reserveDate}>
                        <span className={styles.reserveMonth}>
                          {d ? `${d.getFullYear()}.${String(d.getMonth() + 1).padStart(2, '0')}` : ''}
                        </span>
                        <span className={styles.reserveDay}>
                          {d ? String(d.getDate()).padStart(2, '0') : '--'}
                        </span>
                        <span className={styles.reserveWeek}>{d ? weeks[d.getDay()] : ''}</span>
                      </div>
                      <div className={styles.reserveBody}>
                        <div className={styles.reserveTop}>
                          <span className={styles.reserveTime}>
                            {formatTime(r.startTime)} – {formatTime(r.endTime)}
                          </span>
                          <span className={`badge badge-${r.status.toLowerCase()}`}>
                            {r.statusLabel}
                          </span>
                          {r.expired && <span className="badge badge-gray">未到场</span>}
                        </div>
                        <div className={styles.reserveMeta}>
                          <span>参观人数：{r.visitors} 人</span>
                          <span>
                            联系人：{r.contactName}（{r.contactPhone}）
                          </span>
                          <span>下单于 {formatDateTime(r.createdAt)}</span>
                          {r.verifiedAt && <span>核销于 {formatDateTime(r.verifiedAt)}</span>}
                          {r.cancelledAt && <span>取消于 {formatDateTime(r.cancelledAt)}</span>}
                        </div>
                        <div className={styles.codeRow}>
                          <span>预约码</span>
                          <span className={styles.code}>{r.code}</span>
                          <button className="btn-link text-xs" onClick={() => copyCode(r.code)}>
                            复制
                          </button>
                        </div>
                      </div>
                      <div className={styles.reserveActions}>
                        {r.cancellable && (
                          <button
                            className="btn btn-danger-outline btn-sm"
                            onClick={() => handleCancel(r.id)}
                            disabled={cancellingId === r.id}
                          >
                            {cancellingId === r.id ? '取消中…' : '取消预约'}
                          </button>
                        )}
                        {r.status === 'BOOKED' && !r.cancellable && !r.expired && (
                          <span className="text-xs text-muted">已开始，不可取消</span>
                        )}
                      </div>
                    </div>
                  );
                })}
              </div>
            )}

            <Pagination
              page={myPage}
              size={PAGE_SIZE}
              total={myData.total}
              onChange={setMyPage}
            />
          </>
        )}

        <div className="mt-24">
          <Link href="/" className="btn-link">
            ← 返回首页
          </Link>
        </div>
      </div>

      {/* 预约表单弹窗 */}
      <Modal
        open={!!bookingSlot}
        onClose={() => !booking && setBookingSlot(null)}
        title="填写预约信息"
        width={480}
      >
        {bookingSlot && (
          <form onSubmit={submitBooking}>
            <div className={styles.modalInfo}>
              <strong>
                {formatDateISO(bookingSlot.visitDate)} · {formatTime(bookingSlot.startTime)} –{' '}
                {formatTime(bookingSlot.endTime)}
              </strong>
              <span>
                剩余名额 {bookingSlot.remaining} / {bookingSlot.capacity}
                {bookingSlot.note ? ` · ${bookingSlot.note}` : ''}
              </span>
            </div>

            <div className="form-row">
              <div className="field">
                <label className="field-label">
                  参观人数 <span className="req">*</span>
                </label>
                <select
                  className="select"
                  value={visitors}
                  onChange={(e) => setVisitors(Number(e.target.value))}
                >
                  {[1, 2, 3, 4, 5].map((n) => (
                    <option key={n} value={n} disabled={n > bookingSlot.remaining}>
                      {n} 人{n > bookingSlot.remaining ? '（超出剩余名额）' : ''}
                    </option>
                  ))}
                </select>
              </div>
              <div className="field">
                <label className="field-label">
                  联系人姓名 <span className="req">*</span>
                </label>
                <input
                  className="input"
                  value={contactName}
                  maxLength={20}
                  placeholder="请输入真实姓名"
                  onChange={(e) => setContactName(e.target.value)}
                />
              </div>
            </div>

            <div className="field">
              <label className="field-label">
                联系电话 <span className="req">*</span>
              </label>
              <input
                className="input"
                value={contactPhone}
                maxLength={11}
                inputMode="numeric"
                placeholder="请输入 11 位手机号"
                onChange={(e) => setContactPhone(e.target.value.replace(/\D/g, ''))}
              />
            </div>

            {bookingError && <div className="alert alert-error">{bookingError}</div>}

            <div className="hint" style={{ marginTop: 10 }}>
              <span>每位用户同一时段只能预约一次，最多同时持有 3 个未使用预约。</span>
            </div>

            <div className="flex" style={{ justifyContent: 'flex-end', marginTop: 18 }}>
              <button
                type="button"
                className="btn btn-outline"
                onClick={() => setBookingSlot(null)}
                disabled={booking}
              >
                取消
              </button>
              <button className="btn btn-primary" disabled={booking}>
                {booking ? '提交中…' : '确认预约'}
              </button>
            </div>
          </form>
        )}
      </Modal>

      {/* 预约成功弹窗 */}
      <Modal
        open={!!successReservation}
        onClose={() => setSuccessReservation(null)}
        width={440}
      >
        {successReservation && (
          <div className={styles.successBox}>
            <div className={styles.successIcon}>✓</div>
            <h3 className={styles.successTitle}>预约成功</h3>
            <div className={styles.successCode}>{successReservation.code}</div>
            <p className={styles.successDesc}>
              入馆时请出示以上预约码，由工作人员核销后入场
            </p>
            <div className={styles.modalInfo} style={{ textAlign: 'left' }}>
              <strong>
                {formatDateISO(successReservation.visitDate)} ·{' '}
                {formatTime(successReservation.startTime)} – {formatTime(successReservation.endTime)}
              </strong>
              <span>
                参观人数 {successReservation.visitors} 人 · 联系人 {successReservation.contactName}（
                {successReservation.contactPhone}）
              </span>
            </div>
            <div className="flex" style={{ justifyContent: 'center', marginTop: 6 }}>
              <button
                className="btn btn-primary"
                onClick={() => {
                  setSuccessReservation(null);
                  setTab('my');
                  setMyStatus('');
                  setMyPage(1);
                }}
              >
                查看我的预约
              </button>
              <button className="btn btn-outline" onClick={() => setSuccessReservation(null)}>
                继续浏览时段
              </button>
            </div>
          </div>
        )}
      </Modal>
    </div>
  );
}
