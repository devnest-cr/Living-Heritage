import { AuditLogView } from '@/lib/types';
import { formatDateTime } from '@/lib/utils';

const ACTION_CLASS: Record<string, string> = {
  SUBMIT: 'badge-pending',
  APPROVE: 'badge-published',
  REJECT: 'badge-rejected',
  OFFLINE: 'badge-offline',
};

export default function AuditLogList({ logs }: { logs: AuditLogView[] }) {
  if (!logs || logs.length === 0) {
    return <div className="text-sm text-muted">暂无审核记录</div>;
  }
  return (
    <ul style={{ listStyle: 'none', display: 'flex', flexDirection: 'column', gap: 10 }}>
      {logs.map((log) => (
        <li
          key={log.id}
          style={{
            background: 'var(--surface-2)',
            border: '1px solid var(--line)',
            borderRadius: 9,
            padding: '10px 12px',
            fontSize: 12.5,
          }}
        >
          <div style={{ display: 'flex', alignItems: 'center', gap: 6, flexWrap: 'wrap' }}>
            <span className={`badge ${ACTION_CLASS[log.action] || 'badge-gray'}`}>
              {log.actionLabel}
            </span>
            {log.fromStatus !== log.toStatus && (
              <span className="text-muted">
                {log.fromStatusLabel} → {log.toStatusLabel}
              </span>
            )}
            <span className="text-muted" style={{ marginLeft: 'auto', fontSize: 11.5 }}>
              {formatDateTime(log.createdAt)}
            </span>
          </div>
          <div className="text-muted" style={{ marginTop: 4 }}>
            操作人：{log.operatorName} · 版本 v{log.contentVersion}
          </div>
          {log.reason && (
            <div style={{ marginTop: 4, color: 'var(--ink-2)', lineHeight: 1.6 }}>
              原因：{log.reason}
            </div>
          )}
        </li>
      ))}
    </ul>
  );
}
