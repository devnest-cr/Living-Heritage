'use client';

import { formatNumber } from '@/lib/utils';

interface Series {
  name: string;
  color: string;
  values: number[];
}

interface Props {
  labels: string[];
  series: Series[];
  height?: number;
}

export default function BarChart({ labels, series, height = 240 }: Props) {
  const count = labels.length;
  if (count === 0) {
    return <div className="text-sm text-muted" style={{ padding: 24 }}>暂无数据</div>;
  }

  const W = 860;
  const H = height;
  const padLeft = 44;
  const padRight = 12;
  const padTop = 16;
  const padBottom = 30;
  const plotW = W - padLeft - padRight;
  const plotH = H - padTop - padBottom;

  const maxValue = Math.max(1, ...series.flatMap((s) => s.values));
  // 取整到易读刻度
  const step = niceStep(maxValue / 4);
  const yMax = Math.ceil(maxValue / step) * step;
  const ticks: number[] = [];
  for (let v = 0; v <= yMax + 0.0001; v += step) ticks.push(Math.round(v));

  const groupW = plotW / count;
  const barW = Math.max(1.5, Math.min(18, (groupW * 0.72) / series.length));
  const labelStep = Math.max(1, Math.ceil(count / 12));

  return (
    <div>
      <div style={{ display: 'flex', gap: 16, flexWrap: 'wrap', marginBottom: 8 }}>
        {series.map((s) => (
          <span
            key={s.name}
            style={{ display: 'inline-flex', alignItems: 'center', gap: 6, fontSize: 12.5, color: 'var(--ink-2)' }}
          >
            <span style={{ width: 10, height: 10, borderRadius: 3, background: s.color }} />
            {s.name}
          </span>
        ))}
      </div>
      <svg
        viewBox={`0 0 ${W} ${H}`}
        style={{ width: '100%', height: 'auto', display: 'block' }}
        role="img"
        aria-label="柱状图"
      >
        {ticks.map((t) => {
          const y = padTop + plotH - (t / yMax) * plotH;
          return (
            <g key={t}>
              <line
                x1={padLeft}
                x2={W - padRight}
                y1={y}
                y2={y}
                stroke="#e7dfd3"
                strokeDasharray={t === 0 ? undefined : '3 4'}
              />
              <text x={padLeft - 8} y={y + 4} textAnchor="end" fontSize="11" fill="#8b7f72">
                {t}
              </text>
            </g>
          );
        })}

        {labels.map((label, i) => {
          const groupX = padLeft + i * groupW;
          const innerW = groupW * 0.72;
          const startX = groupX + (groupW - innerW) / 2;
          return (
            <g key={`${label}-${i}`}>
              {series.map((s, si) => {
                const value = s.values[i] || 0;
                const barH = (value / yMax) * plotH;
                const x = startX + si * (innerW / series.length);
                const bw = innerW / series.length - (series.length > 1 ? 1.5 : 0);
                return (
                  <rect
                    key={s.name}
                    x={x}
                    y={padTop + plotH - barH}
                    width={Math.max(barW * 0.2, bw)}
                    height={Math.max(0, barH)}
                    rx={2}
                    fill={s.color}
                    opacity={0.9}
                  >
                    <title>
                      {label} · {s.name}：{formatNumber(value)}
                    </title>
                  </rect>
                );
              })}
              {(i % labelStep === 0 || i === count - 1) && (
                <text
                  x={groupX + groupW / 2}
                  y={H - 10}
                  textAnchor="middle"
                  fontSize="10.5"
                  fill="#8b7f72"
                >
                  {label}
                </text>
              )}
            </g>
          );
        })}
      </svg>
    </div>
  );
}

function niceStep(raw: number): number {
  if (raw <= 1) return 1;
  const pow = Math.pow(10, Math.floor(Math.log10(raw)));
  const n = raw / pow;
  if (n <= 1) return pow;
  if (n <= 2) return 2 * pow;
  if (n <= 5) return 5 * pow;
  return 10 * pow;
}
