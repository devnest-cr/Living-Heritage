'use client';

import { useCallback, useEffect, useState } from 'react';
import { confirmDialog } from '@/components/Confirm';
import Modal from '@/components/Modal';
import Pagination from '@/components/Pagination';
import { toast } from '@/components/Toast';
import {
  AdminSlotView,
  DayOfWeek,
  PageResult,
} from '@/lib/types';
import {
  DAY_LABELS,
  DAY_ORDER,
  addDaysISO,
  dateRange,
  formatTime,
  todayISO,
} from '@/lib/utils';
import {
  batchCreateSlots,
  createAdminSlot,
  deleteAdminSlot,
  getAdminSlots,
  updateAdminSlot,
} from '@/services/admin';
import styles from '../admin.module.css';

const PAGE_SIZE = 20;

interface SlotForm {
  id?: number;
  visitDate: string;
  startTime: string;
  endTime: string;
  capacity: string;
  enabled: boolean;
  note: string;
}

interface TimeRange {
  startTime: string;
  endTime: string;
}

export default function AdminSlotsPage() {
  const [from, setFrom] = useState(todayISO());
  const [to, setTo] = useState(addDaysISO(todayISO(), 30));
  const [page, setPage] = useState(1);
  const [data, setData] = useState<PageResult<AdminSlotView>>({
    records: [],
    total: 0,
    page: 1,
    size: PAGE_SIZE,
  });
  const [loading, setLoading] = useState(true);
  const [busyId, setBusyId] = useState<number | null>(null);

  // 新建 / 编辑
  const [slotModal, setSlotModal] = useState(false);
  const [slotForm, setSlotForm] = useState<SlotForm>({
    visitDate: addDaysISO(todayISO(), 1),
    startTime: '09:00',
    endTime: '11:30',
    capacity: '100',
    enabled: true,
    note: '',
  });
  const [slotError, setSlotError] = useState('');
  const [slotSaving, setSlotSaving] = useState(false);

  // 批量生成
  const [batchOpen, setBatchOpen] = useState(false);
  const [bFrom, setBFrom] = useState(addDaysISO(todayISO(), 1));
  const [bTo, setBTo] = useState(addDaysISO(todayISO(), 14));
  const [bCapacity, setBCapacity] = useState('100');
  const [bClosed, setBClosed] = useState<DayOfWeek[]>(['MONDAY']);
  const [bNote, setBNote] = useState('');
  const [bTimes, setBTimes] = useState<TimeRange[]>([
    { startTime: '09:00', endTime: '11:30' },
    { startTime: '13:30', endTime: '16:30' },
  ]);
  const [bError, setBError] = useState('');
  const [bBusy, setBBusy] = useState(false);

  const load = useCallback(async () => {
    setLoading(true);
    try {
      const res = await getAdminSlots({ from, to, page, size: PAGE_SIZE });
      setData(res);
    } catch (err) {
      toast.error(err instanceof Error ? err.message : '加载失败');
    } finally {
      setLoading(false);
    }
  }, [from, to, page]);

  useEffect(() => {
    queueMicrotask(() => {
      void load();
    });
  }, [load]);

  const openCreate = () => {
    setSlotForm({
      visitDate: addDaysISO(todayISO(), 1),
      startTime: '09:00',
      endTime: '11:30',
      capacity: '100',
      enabled: true,
      note: '',
    });
    setSlotError('');
    setSlotModal(true);
  };

  const openEdit = (slot: AdminSlotView) => {
    setSlotForm({
      id: slot.id,
      visitDate: slot.visitDate,
      startTime: formatTime(slot.startTime),
      endTime: formatTime(slot.endTime),
      capacity: String(slot.capacity),
      enabled: slot.enabled,
      note: slot.note || '',
    });
    setSlotError('');
    setSlotModal(true);
  };

  const submitSlot = async (e: React.FormEvent) => {
    e.preventDefault();
    setSlotError('');
    if (!slotForm.visitDate) {
      setSlotError('请选择日期');
      return;
    }
    if (!slotForm.startTime || !slotForm.endTime) {
      setSlotError('请填写开始和结束时间');
      return;
    }
    if (slotForm.startTime >= slotForm.endTime) {
      setSlotError('结束时间必须晚于开始时间');
      return;
    }
    const capacity = Number(slotForm.capacity);
    if (!Number.isInteger(capacity) || capacity < 1 || capacity > 1000) {
      setSlotError('容量需为 1–1000 之间的整数');
      return;
    }
    if (slotForm.note.trim().length > 100) {
      setSlotError('备注最多 100 个字符');
      return;
    }
    if (slotForm.id && capacity < 0) return;
    const payload = {
      visitDate: slotForm.visitDate,
      startTime: slotForm.startTime,
      endTime: slotForm.endTime,
      capacity,
      enabled: slotForm.enabled,
      note: slotForm.note.trim(),
    };
    setSlotSaving(true);
    try {
      if (slotForm.id) {
        await updateAdminSlot(slotForm.id, payload);
        toast.success('时段已更新');
      } else {
        await createAdminSlot(payload);
        toast.success('时段已创建');
      }
      setSlotModal(false);
      load();
    } catch (err) {
      setSlotError(err instanceof Error ? err.message : '保存失败');
    } finally {
      setSlotSaving(false);
    }
  };

  const toggleEnabled = async (slot: AdminSlotView) => {
    setBusyId(slot.id);
    try {
      await updateAdminSlot(slot.id, {
        visitDate: slot.visitDate,
        startTime: formatTime(slot.startTime),
        endTime: formatTime(slot.endTime),
        capacity: slot.capacity,
        enabled: !slot.enabled,
        note: slot.note || '',
      });
      toast.success(slot.enabled ? '时段已关闭' : '时段已开放');
      load();
    } catch (err) {
      toast.error(err instanceof Error ? err.message : '操作失败');
    } finally {
      setBusyId(null);
    }
  };

  const handleDelete = async (slot: AdminSlotView) => {
    if (!(await confirmDialog({ title: '删除时段', message: '确定删除该时段吗？已有预约的时段无法删除。', confirmText: '删除', danger: true }))) return;
    setBusyId(slot.id);
    try {
      await deleteAdminSlot(slot.id);
      toast.success('时段已删除');
      if (data.records.length === 1 && page > 1) setPage(page - 1);
      else load();
    } catch (err) {
      toast.error(err instanceof Error ? err.message : '删除失败');
    } finally {
      setBusyId(null);
    }
  };

  const toggleClosed = (day: DayOfWeek) => {
    setBClosed((prev) =>
      prev.includes(day) ? prev.filter((d) => d !== day) : [...prev, day]
    );
  };

  const submitBatch = async (e: React.FormEvent) => {
    e.preventDefault();
    setBError('');
    if (!bFrom || !bTo) {
      setBError('请选择起止日期');
      return;
    }
    if (bFrom > bTo) {
      setBError('结束日期不能早于开始日期');
      return;
    }
    if (dateRange(bFrom, bTo).length > 62) {
      setBError('单次批量生成建议不超过 62 天');
      return;
    }
    const capacity = Number(bCapacity);
    if (!Number.isInteger(capacity) || capacity < 1 || capacity > 1000) {
      setBError('容量需为 1–1000 之间的整数');
      return;
    }
    if (bTimes.length < 1 || bTimes.length > 10) {
      setBError('时间段数量需为 1–10 个');
      return;
    }
    for (const t of bTimes) {
      if (!t.startTime || !t.endTime) {
        setBError('请完整填写每个时间段的开始和结束时间');
        return;
      }
      if (t.startTime >= t.endTime) {
        setBError('每个时间段的结束时间必须晚于开始时间');
        return;
      }
    }
    if (bNote.trim().length > 100) {
      setBError('备注最多 100 个字符');
      return;
    }
    setBBusy(true);
    try {
      const res = await batchCreateSlots({
        fromDate: bFrom,
        toDate: bTo,
        capacity,
        closedDays: bClosed,
        times: bTimes,
        note: bNote.trim(),
      });
      toast.success(`批量生成完成：创建 ${res.created} 个时段，跳过 ${res.skipped} 个`);
      setBatchOpen(false);
      setFrom(bFrom);
      setTo(bTo);
      setPage(1);
      load();
    } catch (err) {
      setBError(err instanceof Error ? err.message : '批量生成失败');
    } finally {
      setBBusy(false);
    }
  };

  return (
    <div>
      <div className={styles.head}>
        <div>
          <h1 className={styles.title}>预约时段</h1>
          <div className={styles.subtitle}>
            管理开放预约的参观时段：单个创建或按日期区间批量生成，控制容量与启停
          </div>
        </div>
        <div className={styles.actions}>
          <button className="btn btn-gold btn-sm" onClick={() => { setBError(''); setBatchOpen(true); }}>
            批量生成时段
          </button>
          <button className="btn btn-primary btn-sm" onClick={openCreate}>
            ＋ 新建时段
          </button>
        </div>
      </div>

      <div className={styles.filters}>
        <label className="text-sm text-muted">日期范围</label>
        <input
          className="input"
          type="date"
          value={from}
          onChange={(e) => {
            setFrom(e.target.value);
            setPage(1);
          }}
        />
        <span className="text-muted">至</span>
        <input
          className="input"
          type="date"
          value={to}
          onChange={(e) => {
            setTo(e.target.value);
            setPage(1);
          }}
        />
        <button className="btn btn-outline btn-sm" onClick={load}>
          刷新
        </button>
        <span className={styles.spacer} />
        <span className="text-sm text-muted">共 {data.total} 个时段</span>
      </div>

      {loading ? (
        <div className="loading-block">
          <span className="spinner" />
          时段加载中…
        </div>
      ) : data.records.length === 0 ? (
        <div className="empty">
          <div className="empty-icon">◷</div>
          <div className="empty-title">该日期范围内暂无时段</div>
          <p className="text-sm mb-12">可以新建单个时段，或使用批量生成快速排期</p>
          <button className="btn btn-primary btn-sm" onClick={openCreate}>
            ＋ 新建时段
          </button>
        </div>
      ) : (
        <div className="table-wrap">
          <table className="data-table">
            <thead>
              <tr>
                <th>日期</th>
                <th>时间</th>
                <th>容量</th>
                <th>已预约</th>
                <th>剩余</th>
                <th>状态</th>
                <th>备注</th>
                <th>操作</th>
              </tr>
            </thead>
            <tbody>
              {data.records.map((slot) => (
                <tr key={slot.id}>
                  <td style={{ fontWeight: 600 }}>{slot.visitDate}</td>
                  <td>
                    {formatTime(slot.startTime)} – {formatTime(slot.endTime)}
                  </td>
                  <td>{slot.capacity}</td>
                  <td>{slot.reserved}</td>
                  <td>
                    <span style={{ color: slot.remaining <= 0 ? 'var(--err)' : 'var(--ok)', fontWeight: 600 }}>
                      {slot.remaining}
                    </span>
                  </td>
                  <td>
                    <div className="flex">
                      <button
                        className={`${styles.switch} ${slot.enabled ? styles.switchOn : ''}`}
                        disabled={busyId === slot.id}
                        onClick={() => toggleEnabled(slot)}
                        aria-label={slot.enabled ? '关闭' : '开放'}
                      />
                      <span
                        className="text-sm"
                        style={{ color: slot.enabled ? 'var(--ok)' : 'var(--ink-3)' }}
                      >
                        {slot.enabled ? '开放' : '已关闭'}
                      </span>
                    </div>
                  </td>
                  <td className="cell-ellipsis" title={slot.note || ''}>
                    {slot.note || '—'}
                  </td>
                  <td>
                    <div className="table-actions">
                      <button
                        className="btn btn-outline btn-sm"
                        onClick={() => openEdit(slot)}
                      >
                        编辑
                      </button>
                      <button
                        className="btn btn-danger-outline btn-sm"
                        disabled={busyId === slot.id || slot.reserved > 0}
                        title={slot.reserved > 0 ? '已有预约，无法删除' : '删除时段'}
                        onClick={() => handleDelete(slot)}
                      >
                        删除
                      </button>
                    </div>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}

      <Pagination page={page} size={PAGE_SIZE} total={data.total} onChange={setPage} />

      {/* 新建 / 编辑时段 */}
      <Modal
        open={slotModal}
        onClose={() => !slotSaving && setSlotModal(false)}
        title={slotForm.id ? '编辑时段' : '新建时段'}
        width={520}
      >
        <form onSubmit={submitSlot}>
          <div className="field">
            <label className="field-label">
              参观日期 <span className="req">*</span>
            </label>
            <input
              className="input"
              type="date"
              value={slotForm.visitDate}
              onChange={(e) => setSlotForm({ ...slotForm, visitDate: e.target.value })}
            />
          </div>
          <div className="form-row">
            <div className="field">
              <label className="field-label">
                开始时间 <span className="req">*</span>
              </label>
              <input
                className="input"
                type="time"
                value={slotForm.startTime}
                onChange={(e) => setSlotForm({ ...slotForm, startTime: e.target.value })}
              />
            </div>
            <div className="field">
              <label className="field-label">
                结束时间 <span className="req">*</span>
              </label>
              <input
                className="input"
                type="time"
                value={slotForm.endTime}
                onChange={(e) => setSlotForm({ ...slotForm, endTime: e.target.value })}
              />
            </div>
          </div>
          <div className="form-row">
            <div className="field">
              <label className="field-label">
                容量（人数） <span className="req">*</span>
              </label>
              <input
                className="input"
                type="number"
                min={1}
                max={1000}
                value={slotForm.capacity}
                onChange={(e) => setSlotForm({ ...slotForm, capacity: e.target.value })}
              />
              <div className="hint">
                <span>1–1000 人</span>
              </div>
            </div>
            <div className="field">
              <label className="field-label">状态</label>
              <label className="checkbox" style={{ height: 38 }}>
                <input
                  type="checkbox"
                  checked={slotForm.enabled}
                  onChange={(e) => setSlotForm({ ...slotForm, enabled: e.target.checked })}
                />
                开放预约
              </label>
            </div>
          </div>
          <div className="field">
            <label className="field-label">备注</label>
            <input
              className="input"
              value={slotForm.note}
              maxLength={100}
              placeholder="可选，如：讲解场次、团队预约等，最多 100 字"
              onChange={(e) => setSlotForm({ ...slotForm, note: e.target.value })}
            />
          </div>
          {slotError && <div className="alert alert-error">{slotError}</div>}
          <div className="flex" style={{ justifyContent: 'flex-end', marginTop: 16 }}>
            <button
              type="button"
              className="btn btn-outline"
              onClick={() => setSlotModal(false)}
              disabled={slotSaving}
            >
              取消
            </button>
            <button className="btn btn-primary" disabled={slotSaving}>
              {slotSaving ? '保存中…' : slotForm.id ? '保存修改' : '创建时段'}
            </button>
          </div>
        </form>
      </Modal>

      {/* 批量生成 */}
      <Modal
        open={batchOpen}
        onClose={() => !bBusy && setBatchOpen(false)}
        title="批量生成时段"
        width={620}
      >
        <form onSubmit={submitBatch}>
          <div className="form-row">
            <div className="field">
              <label className="field-label">
                开始日期 <span className="req">*</span>
              </label>
              <input
                className="input"
                type="date"
                value={bFrom}
                onChange={(e) => setBFrom(e.target.value)}
              />
            </div>
            <div className="field">
              <label className="field-label">
                结束日期 <span className="req">*</span>
              </label>
              <input
                className="input"
                type="date"
                value={bTo}
                onChange={(e) => setBTo(e.target.value)}
              />
            </div>
          </div>

          <div className="field">
            <label className="field-label">闭馆日（跳过这些星期）</label>
            <div className="flex flex-wrap" style={{ gap: 8 }}>
              {DAY_ORDER.map((day) => (
                <label key={day} className="checkbox">
                  <input
                    type="checkbox"
                    checked={bClosed.includes(day)}
                    onChange={() => toggleClosed(day)}
                  />
                  {DAY_LABELS[day]}
                </label>
              ))}
            </div>
          </div>

          <div className="field">
            <label className="field-label">
              每天时间段（1–10 个） <span className="req">*</span>
            </label>
            <div style={{ display: 'flex', flexDirection: 'column', gap: 8 }}>
              {bTimes.map((t, idx) => (
                <div key={idx} className="flex">
                  <input
                    className="input"
                    type="time"
                    value={t.startTime}
                    onChange={(e) =>
                      setBTimes((prev) =>
                        prev.map((item, i) =>
                          i === idx ? { ...item, startTime: e.target.value } : item
                        )
                      )
                    }
                  />
                  <span className="text-muted">至</span>
                  <input
                    className="input"
                    type="time"
                    value={t.endTime}
                    onChange={(e) =>
                      setBTimes((prev) =>
                        prev.map((item, i) =>
                          i === idx ? { ...item, endTime: e.target.value } : item
                        )
                      )
                    }
                  />
                  <button
                    type="button"
                    className="btn btn-ghost btn-sm"
                    style={{ color: 'var(--err)' }}
                    disabled={bTimes.length <= 1}
                    onClick={() => setBTimes((prev) => prev.filter((_, i) => i !== idx))}
                  >
                    移除
                  </button>
                </div>
              ))}
            </div>
            <button
              type="button"
              className="btn btn-outline btn-sm mt-8"
              disabled={bTimes.length >= 10}
              onClick={() =>
                setBTimes((prev) => [...prev, { startTime: '14:00', endTime: '16:00' }])
              }
            >
              ＋ 添加时间段
            </button>
          </div>

          <div className="form-row">
            <div className="field">
              <label className="field-label">
                每场容量（人数） <span className="req">*</span>
              </label>
              <input
                className="input"
                type="number"
                min={1}
                max={1000}
                value={bCapacity}
                onChange={(e) => setBCapacity(e.target.value)}
              />
            </div>
            <div className="field">
              <label className="field-label">备注</label>
              <input
                className="input"
                value={bNote}
                maxLength={100}
                placeholder="可选，最多 100 字"
                onChange={(e) => setBNote(e.target.value)}
              />
            </div>
          </div>

          <div className="hint">
            <span>
              已有时段重叠或已过时间的日期会被自动跳过，批量完成后在列表中查看生成结果。
            </span>
          </div>

          {bError && <div className="alert alert-error mt-12">{bError}</div>}

          <div className="flex" style={{ justifyContent: 'flex-end', marginTop: 16 }}>
            <button
              type="button"
              className="btn btn-outline"
              onClick={() => setBatchOpen(false)}
              disabled={bBusy}
            >
              取消
            </button>
            <button className="btn btn-primary" disabled={bBusy}>
              {bBusy ? '生成中…' : '开始生成'}
            </button>
          </div>
        </form>
      </Modal>
    </div>
  );
}
