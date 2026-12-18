'use client';

import { useEffect, useState } from 'react';

type ToastType = 'success' | 'error' | 'info';

interface ToastItem {
  id: number;
  message: string;
  type: ToastType;
}

type Listener = (item: Omit<ToastItem, 'id'>) => void;

const listeners = new Set<Listener>();
let seed = 0;

function emit(message: string, type: ToastType) {
  if (!message) return;
  listeners.forEach((fn) => fn({ message, type }));
}

export const toast = {
  success: (message: string) => emit(message, 'success'),
  error: (message: string) => emit(message, 'error'),
  info: (message: string) => emit(message, 'info'),
};

export default function ToastHost() {
  const [items, setItems] = useState<ToastItem[]>([]);

  useEffect(() => {
    const listener: Listener = (item) => {
      const id = ++seed;
      setItems((prev) => [...prev.slice(-3), { ...item, id }]);
      setTimeout(() => {
        setItems((prev) => prev.filter((t) => t.id !== id));
      }, 3200);
    };
    listeners.add(listener);
    return () => {
      listeners.delete(listener);
    };
  }, []);

  if (items.length === 0) return null;

  return (
    <div
      style={{
        position: 'fixed',
        top: 20,
        left: '50%',
        transform: 'translateX(-50%)',
        zIndex: 9999,
        display: 'flex',
        flexDirection: 'column',
        gap: 8,
        pointerEvents: 'none',
        alignItems: 'center',
      }}
    >
      {items.map((item) => {
        const palette =
          item.type === 'success'
            ? { bg: '#e9f5ee', border: '#bfe0cb', color: '#22603d' }
            : item.type === 'error'
              ? { bg: '#fdeeec', border: '#f2c6c1', color: '#9c2a1f' }
              : { bg: '#ebf2fb', border: '#c6d8f0', color: '#244d82' };
        return (
          <div
            key={item.id}
            role="status"
            style={{
              pointerEvents: 'auto',
              padding: '9px 18px',
              borderRadius: 10,
              fontSize: 14,
              background: palette.bg,
              border: `1px solid ${palette.border}`,
              color: palette.color,
              boxShadow: '0 8px 24px rgba(36,28,22,.12)',
              maxWidth: 'min(520px, 90vw)',
              animation: 'toast-in .2s ease',
            }}
          >
            {item.message}
          </div>
        );
      })}
      <style>{`@keyframes toast-in{from{opacity:0;transform:translateY(-8px)}to{opacity:1;transform:none}}`}</style>
    </div>
  );
}
