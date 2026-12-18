'use client';

import { ReactNode, useEffect, useRef, useState } from 'react';
import Modal from './Modal';
import styles from './Confirm.module.css';

export interface ConfirmOptions {
  title?: string;
  message: ReactNode;
  confirmText?: string;
  cancelText?: string;
  danger?: boolean;
}

interface Pending {
  options: ConfirmOptions;
  resolve: (value: boolean) => void;
}

let push: ((p: Pending) => void) | null = null;

/** 全局确认弹窗，返回 Promise<boolean>；用法：if (!(await confirmDialog({...}))) return; */
export function confirmDialog(options: ConfirmOptions | string): Promise<boolean> {
  const opts: ConfirmOptions = typeof options === 'string' ? { message: options } : options;
  if (!push) return Promise.resolve(false);
  return new Promise<boolean>((resolve) => {
    push!({ options: opts, resolve });
  });
}

export default function ConfirmHost() {
  const [pending, setPending] = useState<Pending | null>(null);
  const current = useRef<Pending | null>(null);

  useEffect(() => {
    push = (next) => {
      const prev = current.current;
      current.current = next;
      setPending(next);
      prev?.resolve(false);
    };
    return () => {
      push = null;
    };
  }, []);

  if (!pending) return null;

  const { options } = pending;
  const danger = !!options.danger;

  const close = (value: boolean) => {
    const p = current.current;
    current.current = null;
    setPending(null);
    p?.resolve(value);
  };

  return (
    <Modal open onClose={() => close(false)} title={options.title || '请确认'} width={440}>
      <div className={styles.content}>
        <div className={`${styles.icon} ${danger ? styles.iconDanger : styles.iconInfo}`}>
          {danger ? '!' : '?'}
        </div>
        <div className={styles.message}>{options.message}</div>
      </div>
      <div className={styles.actions}>
        <button type="button" className="btn btn-outline" onClick={() => close(false)}>
          {options.cancelText || '取消'}
        </button>
        <button
          type="button"
          className={`btn ${danger ? 'btn-danger' : 'btn-primary'}`}
          onClick={() => close(true)}
          autoFocus
        >
          {options.confirmText || '确定'}
        </button>
      </div>
    </Modal>
  );
}
