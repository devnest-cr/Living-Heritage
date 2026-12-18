import {
  AuditAction,
  CommentStatus,
  ContentStatus,
  ContentType,
  DayOfWeek,
  HeritageLevel,
  MediaKind,
  ReservationStatus,
  Role,
} from './types';

// ========== 文案映射 ==========
export const CONTENT_TYPE_LABELS: Record<ContentType, string> = {
  ITEM: '展品',
  INHERITOR: '传承人',
  EXHIBITION: '展览',
};

export const CONTENT_TYPE_PATHS: Record<ContentType, string> = {
  ITEM: 'items',
  INHERITOR: 'inheritors',
  EXHIBITION: 'exhibitions',
};

export const CONTENT_STATUS_LABELS: Record<ContentStatus, string> = {
  DRAFT: '草稿',
  PENDING: '待审核',
  PUBLISHED: '已发布',
  REJECTED: '已驳回',
  OFFLINE: '已下架',
};

export const HERITAGE_LEVEL_LABELS: Record<HeritageLevel, string> = {
  NATIONAL: '国家级',
  PROVINCIAL: '省级',
  MUNICIPAL: '市级',
  COUNTY: '县级',
};

export const ROLE_LABELS: Record<Role, string> = {
  USER: '注册用户',
  EDITOR: '内容编辑',
  AUDITOR: '审核员',
  ADMIN: '系统管理员',
};

export const COMMENT_STATUS_LABELS: Record<CommentStatus, string> = {
  VISIBLE: '显示中',
  HIDDEN: '已隐藏',
};

export const RESERVATION_STATUS_LABELS: Record<ReservationStatus, string> = {
  BOOKED: '已预约',
  CANCELLED: '已取消',
  VERIFIED: '已核销',
};

export const AUDIT_ACTION_LABELS: Record<AuditAction, string> = {
  SUBMIT: '提交审核',
  APPROVE: '审核通过',
  REJECT: '审核驳回',
  OFFLINE: '下架',
};

export const MEDIA_KIND_LABELS: Record<MediaKind, string> = {
  IMAGE: '图片',
  VIDEO: '视频',
  AUDIO: '音频',
};

export const DAY_LABELS: Record<DayOfWeek, string> = {
  MONDAY: '周一',
  TUESDAY: '周二',
  WEDNESDAY: '周三',
  THURSDAY: '周四',
  FRIDAY: '周五',
  SATURDAY: '周六',
  SUNDAY: '周日',
};

export const DAY_ORDER: DayOfWeek[] = [
  'MONDAY',
  'TUESDAY',
  'WEDNESDAY',
  'THURSDAY',
  'FRIDAY',
  'SATURDAY',
  'SUNDAY',
];

export const CONTENT_STATUS_OPTIONS = Object.keys(CONTENT_STATUS_LABELS) as ContentStatus[];
export const HERITAGE_LEVEL_OPTIONS = Object.keys(HERITAGE_LEVEL_LABELS) as HeritageLevel[];
export const ROLE_OPTIONS = Object.keys(ROLE_LABELS) as Role[];
export const CONTENT_TYPE_OPTIONS = Object.keys(CONTENT_TYPE_LABELS) as ContentType[];
export const MEDIA_KIND_OPTIONS = Object.keys(MEDIA_KIND_LABELS) as MediaKind[];
export const AUDIT_ACTION_OPTIONS = Object.keys(AUDIT_ACTION_LABELS) as AuditAction[];

export function statusBadgeClass(status: string): string {
  return 'badge-' + status.toLowerCase();
}

export function levelBadgeClass(level?: string | null): string {
  return level ? 'badge-level badge-level-' + level.toLowerCase() : 'badge badge-gray';
}

// ========== 日期时间 ==========
function pad(n: number): string {
  return n < 10 ? '0' + n : String(n);
}

/** 解析后端 LocalDateTime（无时区，按本地时间理解） */
export function parseDateTime(value?: string | null): Date | null {
  if (!value) return null;
  const m = /^(\d{4})-(\d{2})-(\d{2})(?:[T ](\d{2}):(\d{2})(?::(\d{2}))?)?/.exec(value);
  if (!m) return null;
  const d = new Date(
    Number(m[1]),
    Number(m[2]) - 1,
    Number(m[3]),
    Number(m[4] || 0),
    Number(m[5] || 0),
    Number(m[6] || 0)
  );
  return isNaN(d.getTime()) ? null : d;
}

/** 2026年12月16日 */
export function formatDate(value?: string | null): string {
  const d = parseDateTime(value);
  if (!d) return '—';
  return `${d.getFullYear()}年${d.getMonth() + 1}月${d.getDate()}日`;
}

/** 2026-12-16 */
export function formatDateISO(value?: string | null): string {
  const parsed = parseDateTime(value);
  if (!parsed) return '—';
  return `${parsed.getFullYear()}-${pad(parsed.getMonth() + 1)}-${pad(parsed.getDate())}`;
}

/** 12月16日 */
export function formatMonthDay(value?: string | null): string {
  const parsed = parseDateTime(value);
  if (!parsed) return '—';
  return `${parsed.getMonth() + 1}月${parsed.getDate()}日`;
}

/** 2026-12-16 14:30 */
export function formatDateTime(value?: string | null): string {
  const d = parseDateTime(value);
  if (!d) return '—';
  return `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())} ${pad(d.getHours())}:${pad(
    d.getMinutes()
  )}`;
}

/** HH:mm */
export function formatTime(value?: string | null): string {
  if (!value) return '—';
  const m = /^(\d{2}):(\d{2})/.exec(value);
  return m ? `${m[1]}:${m[2]}` : value;
}

/** yyyy-MM-dd（本地今天） */
export function todayISO(): string {
  const d = new Date();
  return `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())}`;
}

/** yyyy-MM-dd 加减天数 */
export function addDaysISO(base: string, days: number): string {
  const m = /^(\d{4})-(\d{2})-(\d{2})/.exec(base);
  const d = m ? new Date(Number(m[1]), Number(m[2]) - 1, Number(m[3])) : new Date();
  d.setDate(d.getDate() + days);
  return `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())}`;
}

/** yyyy-MM-dd → 12月16日 周三 */
export function formatDateWithWeekday(value?: string | null): string {
  const d = parseDateTime(value);
  if (!d) return '—';
  const weeks = ['周日', '周一', '周二', '周三', '周四', '周五', '周六'];
  return `${d.getMonth() + 1}月${d.getDate()}日 ${weeks[d.getDay()]}`;
}

/** 相对时间：刚刚 / 3 小时前 / 2 天前 / 具体日期 */
export function formatRelative(value?: string | null): string {
  const d = parseDateTime(value);
  if (!d) return '—';
  const diff = Date.now() - d.getTime();
  if (diff < 0) return formatDateTime(value);
  const minute = 60 * 1000;
  const hour = 60 * minute;
  const day = 24 * hour;
  if (diff < minute) return '刚刚';
  if (diff < hour) return `${Math.floor(diff / minute)} 分钟前`;
  if (diff < day) return `${Math.floor(diff / hour)} 小时前`;
  if (diff < 7 * day) return `${Math.floor(diff / day)} 天前`;
  return formatDateISO(value);
}

// ========== 其他工具 ==========
export function formatFileSize(bytes: number): string {
  if (!bytes || bytes <= 0) return '0 B';
  const k = 1024;
  const sizes = ['B', 'KB', 'MB', 'GB'];
  const i = Math.min(Math.floor(Math.log(bytes) / Math.log(k)), sizes.length - 1);
  return `${(bytes / Math.pow(k, i)).toFixed(i === 0 ? 0 : 1)} ${sizes[i]}`;
}

export function formatNumber(n: number | null | undefined): string {
  if (n === null || n === undefined) return '0';
  return n.toLocaleString('zh-CN');
}

export function errorMessage(err: unknown, fallback = '操作失败'): string {
  if (err instanceof Error && err.message) return err.message;
  return fallback;
}

/** 取名称首字用于印章式封面 */
export function initialOf(name?: string | null): string {
  if (!name) return '遗';
  return Array.from(name.trim())[0] || '遗';
}

/** 生成分页页码序列，0 表示省略号 */
export function pageNumbers(current: number, totalPages: number): number[] {
  if (totalPages <= 7) {
    return Array.from({ length: totalPages }, (_, i) => i + 1);
  }
  const pages: number[] = [1];
  const start = Math.max(2, current - 1);
  const end = Math.min(totalPages - 1, current + 1);
  if (start > 2) pages.push(0);
  for (let i = start; i <= end; i++) pages.push(i);
  if (end < totalPages - 1) pages.push(0);
  pages.push(totalPages);
  return pages;
}

/** 展会状态 */
export function exhibitionPhase(startDate?: string | null, endDate?: string | null): {
  label: string;
  className: string;
} {
  const today = todayISO();
  if (startDate && today < startDate) return { label: '即将开展', className: 'badge-pending' };
  if (endDate && today > endDate) return { label: '已结束', className: 'badge-gray' };
  if (!startDate && !endDate) return { label: '常设展览', className: 'badge-published' };
  return { label: '展出中', className: 'badge-published' };
}

/** 生成日期区间数组 */
export function dateRange(from: string, to: string): string[] {
  const result: string[] = [];
  if (!from || !to || from > to) return result;
  let cur = from;
  let guard = 0;
  while (cur <= to && guard < 400) {
    result.push(cur);
    cur = addDaysISO(cur, 1);
    guard++;
  }
  return result;
}

export function clamp(n: number, min: number, max: number): number {
  return Math.min(Math.max(n, min), max);
}
