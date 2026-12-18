import { CONTENT_STATUS_LABELS, statusBadgeClass } from '@/lib/utils';
import { ContentStatus } from '@/lib/types';

export default function StatusBadge({
  status,
  label,
}: {
  status: ContentStatus | string;
  label?: string | null;
}) {
  const text = label || CONTENT_STATUS_LABELS[status as ContentStatus] || status;
  return <span className={`badge ${statusBadgeClass(status)}`}>{text}</span>;
}
