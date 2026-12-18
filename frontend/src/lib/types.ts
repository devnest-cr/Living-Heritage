// ========== 通用结构 ==========
export interface Result<T = unknown> {
  code: number;
  message: string;
  data: T | null;
}

export interface PageResult<T> {
  records: T[];
  total: number;
  page: number;
  size: number;
}

// ========== 枚举 ==========
export type ContentType = 'ITEM' | 'INHERITOR' | 'EXHIBITION';
export type ContentStatus = 'DRAFT' | 'PENDING' | 'PUBLISHED' | 'REJECTED' | 'OFFLINE';
export type HeritageLevel = 'NATIONAL' | 'PROVINCIAL' | 'MUNICIPAL' | 'COUNTY';
export type Role = 'USER' | 'EDITOR' | 'AUDITOR' | 'ADMIN';
export type CommentStatus = 'VISIBLE' | 'HIDDEN';
export type ReservationStatus = 'BOOKED' | 'CANCELLED' | 'VERIFIED';
export type AuditAction = 'SUBMIT' | 'APPROVE' | 'REJECT' | 'OFFLINE';
export type MediaKind = 'IMAGE' | 'VIDEO' | 'AUDIO';
export type DayOfWeek =
  | 'MONDAY'
  | 'TUESDAY'
  | 'WEDNESDAY'
  | 'THURSDAY'
  | 'FRIDAY'
  | 'SATURDAY'
  | 'SUNDAY';

/** yyyy-MM-dd */
export type LocalDate = string;
/** HH:mm:ss */
export type LocalTime = string;
/** yyyy-MM-ddTHH:mm:ss */
export type LocalDateTime = string;

/** 统计通用项：key 为枚举名或 id，label 直接展示 */
export interface NamedCount {
  key: string;
  label: string;
  count: number;
}

// ========== 认证 ==========
export interface LoginRequest {
  username: string;
  password: string;
}

export interface RegisterRequest {
  username: string;
  password: string;
  nickname?: string;
}

export interface ChangePasswordRequest {
  oldPassword: string;
  newPassword: string;
}

export interface UserInfo {
  id: number;
  username: string;
  nickname: string;
  role: Role;
  roleLabel: string;
  enabled: boolean;
}

/** 兼容旧命名 */
export type CurrentUser = UserInfo;

export interface LoginResponse {
  token: string;
  expiresIn: number;
  user: UserInfo;
}

// ========== 前台 ==========
export interface CategoryView {
  id: number;
  name: string;
  description: string | null;
  sortOrder: number;
}

export interface ItemCardView {
  id: number;
  name: string;
  categoryId: number | null;
  categoryName: string | null;
  level: HeritageLevel | null;
  levelLabel: string | null;
  region: string | null;
  summary: string | null;
  viewCount: number;
  publishedAt: LocalDateTime | null;
}

export interface ItemDetailView extends ItemCardView {
  content: string | null;
}

export interface InheritorCardView {
  id: number;
  name: string;
  level: HeritageLevel | null;
  levelLabel: string | null;
  region: string | null;
  birthYear: number | null;
  summary: string | null;
  viewCount: number;
  publishedAt: LocalDateTime | null;
}

export interface InheritorDetailView extends InheritorCardView {
  content: string | null;
  items: ItemCardView[];
}

export interface ExhibitionCardView {
  id: number;
  name: string;
  subtitle: string | null;
  summary: string | null;
  startDate: LocalDate | null;
  endDate: LocalDate | null;
  viewCount: number;
  publishedAt: LocalDateTime | null;
}

export interface ExhibitionStopView {
  no: number;
  note: string | null;
  item: ItemCardView;
}

export interface ExhibitionDetailView extends ExhibitionCardView {
  content: string | null;
  items: ExhibitionStopView[];
}

export interface CommentView {
  id: number;
  userId: number;
  nickname: string;
  content: string;
  createdAt: LocalDateTime;
}

export interface SlotView {
  id: number;
  visitDate: LocalDate;
  startTime: LocalTime;
  endTime: LocalTime;
  capacity: number;
  remaining: number;
  bookable: boolean;
  note: string | null;
}

export interface PublicOverviewView {
  items: number;
  inheritors: number;
  exhibitions: number;
  totalViews: number;
}

export interface RankingView {
  type: ContentType;
  typeLabel: string;
  id: number;
  name: string;
  viewCount: number;
}

export interface DistributionView {
  byCategory: NamedCount[];
  byLevel: NamedCount[];
  byRegion: NamedCount[];
}

// ========== 个人功能 ==========
export interface FavoriteRequest {
  type: ContentType;
  targetId: number;
}

export interface FavoriteStatusView {
  favorited: boolean;
  count: number;
}

export interface FavoriteView {
  id: number;
  type: ContentType;
  typeLabel: string;
  targetId: number;
  name: string;
  available: boolean;
  createdAt: LocalDateTime;
}

export interface CommentRequest {
  type: ContentType;
  targetId: number;
  content: string;
}

export interface MyCommentView {
  id: number;
  type: ContentType;
  typeLabel: string;
  targetId: number;
  targetName: string;
  content: string;
  status: CommentStatus;
  statusLabel: string;
  hiddenReason: string | null;
  createdAt: LocalDateTime;
}

export interface ReservationRequest {
  slotId: number;
  visitors: number;
  contactName: string;
  contactPhone: string;
}

export interface ReservationView {
  id: number;
  code: string;
  status: ReservationStatus;
  statusLabel: string;
  expired: boolean;
  cancellable: boolean;
  visitors: number;
  contactName: string;
  contactPhone: string;
  slotId: number;
  visitDate: LocalDate;
  startTime: LocalTime;
  endTime: LocalTime;
  createdAt: LocalDateTime;
  cancelledAt: LocalDateTime | null;
  verifiedAt: LocalDateTime | null;
}

// ========== 内容后台 ==========
export interface AdminContentMeta {
  status: ContentStatus;
  statusLabel: string;
  version: number;
  creatorId: number;
  creatorName: string;
  viewCount: number;
  createdAt: LocalDateTime;
  updatedAt: LocalDateTime;
  publishedAt: LocalDateTime | null;
}

export interface AdminItemView extends AdminContentMeta {
  id: number;
  name: string;
  categoryId: number | null;
  categoryName: string | null;
  level: HeritageLevel | null;
  levelLabel: string | null;
  region: string | null;
  summary: string | null;
}

export interface AdminItemDetail extends AdminItemView {
  content: string | null;
}

export interface ItemRequest {
  name: string;
  categoryId?: number | null;
  level?: HeritageLevel | null;
  region?: string;
  summary?: string;
  content?: string;
  version?: number;
}

export interface RelatedItemView {
  id: number;
  name: string;
  status: ContentStatus;
  statusLabel: string;
}

export interface AdminInheritorView extends AdminContentMeta {
  id: number;
  name: string;
  level: HeritageLevel | null;
  levelLabel: string | null;
  region: string | null;
  birthYear: number | null;
  summary: string | null;
}

export interface AdminInheritorDetail extends AdminInheritorView {
  content: string | null;
  items: RelatedItemView[];
}

export interface InheritorRequest {
  name: string;
  level?: HeritageLevel | null;
  region?: string;
  birthYear?: number | null;
  summary?: string;
  content?: string;
  itemIds?: number[];
  version?: number;
}

export interface ExhibitionItemView {
  itemId: number;
  name: string;
  status: ContentStatus;
  statusLabel: string;
  sortOrder: number;
  note: string | null;
}

export interface AdminExhibitionView extends AdminContentMeta {
  id: number;
  name: string;
  subtitle: string | null;
  summary: string | null;
  startDate: LocalDate | null;
  endDate: LocalDate | null;
}

export interface AdminExhibitionDetail extends AdminExhibitionView {
  content: string | null;
  items: ExhibitionItemView[];
}

export interface ExhibitionItemRequest {
  itemId: number;
  note?: string | null;
}

export interface ExhibitionRequest {
  name: string;
  subtitle?: string;
  summary?: string;
  content?: string;
  startDate?: LocalDate | null;
  endDate?: LocalDate | null;
  items?: ExhibitionItemRequest[];
  version?: number;
}

export interface ReasonRequest {
  reason?: string;
}

export interface AuditLogView {
  id: number;
  type: ContentType;
  typeLabel: string;
  contentId: number;
  contentName: string;
  action: AuditAction;
  actionLabel: string;
  fromStatus: ContentStatus;
  fromStatusLabel: string;
  toStatus: ContentStatus;
  toStatusLabel: string;
  reason: string | null;
  contentVersion: number;
  operatorId: number;
  operatorName: string;
  createdAt: LocalDateTime;
}

// ========== 媒体 ==========
export interface MediaView {
  id: number;
  originalName: string;
  kind: MediaKind;
  kindLabel: string;
  contentType: string;
  size: number;
  width: number | null;
  height: number | null;
  url: string;
  thumbnailUrl: string | null;
  refCount: number;
  uploaderName: string | null;
  createdAt: LocalDateTime;
}

export interface MediaCheckView {
  exists: boolean;
  media: MediaView | null;
  chunkSize: number;
  totalChunks: number;
  uploadedChunks: number[];
}

export interface MergeRequest {
  md5: string;
  filename: string;
  size: number;
}

// ========== 审核台 ==========
export interface AuditTaskView {
  type: ContentType;
  typeLabel: string;
  contentId: number;
  name: string;
  creatorId: number;
  creatorName: string;
  version: number;
  republish: boolean;
  submittedAt: LocalDateTime;
}

export interface FieldDiff {
  label: string;
  before: string | null;
  after: string | null;
  changed: boolean;
}

export interface AuditDetailView {
  type: ContentType;
  typeLabel: string;
  contentId: number;
  name: string;
  status: ContentStatus;
  statusLabel: string;
  version: number;
  creatorId: number;
  creatorName: string;
  updatedAt: LocalDateTime;
  publishedAt: LocalDateTime | null;
  lastSnapshotNo: number | null;
  lastSnapshotAt: LocalDateTime | null;
  fields: FieldDiff[];
  history: AuditLogView[];
}

export interface AuditDecisionRequest {
  version: number;
  reason?: string;
}

// ========== 评论管理 ==========
export interface AdminCommentView {
  id: number;
  type: ContentType;
  typeLabel: string;
  targetId: number;
  targetName: string;
  userId: number;
  username: string;
  nickname: string;
  content: string;
  status: CommentStatus;
  statusLabel: string;
  hiddenReason: string | null;
  hiddenByName: string | null;
  hiddenAt: LocalDateTime | null;
  createdAt: LocalDateTime;
}

// ========== 系统管理 ==========
export interface AdminUserView {
  id: number;
  username: string;
  nickname: string;
  role: Role;
  roleLabel: string;
  enabled: boolean;
  createdAt: LocalDateTime;
  updatedAt: LocalDateTime;
}

export interface CreateUserRequest {
  username: string;
  password: string;
  nickname?: string;
  role: Role;
}

export interface UpdateRoleRequest {
  role: Role;
}

export interface UpdateStatusRequest {
  enabled: boolean;
}

export interface ResetPasswordRequest {
  newPassword: string;
}

export interface AdminCategoryView {
  id: number;
  name: string;
  description: string | null;
  sortOrder: number;
  enabled: boolean;
  createdAt: LocalDateTime;
  updatedAt: LocalDateTime;
}

export interface CategoryRequest {
  name: string;
  description?: string;
  sortOrder?: number;
}

export interface AdminSlotView {
  id: number;
  visitDate: LocalDate;
  startTime: LocalTime;
  endTime: LocalTime;
  capacity: number;
  reserved: number;
  remaining: number;
  enabled: boolean;
  note: string | null;
  createdAt: LocalDateTime;
  updatedAt: LocalDateTime;
}

export interface SlotRequest {
  visitDate: LocalDate;
  startTime: LocalTime;
  endTime: LocalTime;
  capacity: number;
  enabled?: boolean;
  note?: string;
}

export interface SlotTimeRange {
  startTime: LocalTime;
  endTime: LocalTime;
}

export interface SlotBatchRequest {
  fromDate: LocalDate;
  toDate: LocalDate;
  times: SlotTimeRange[];
  capacity: number;
  closedDays?: DayOfWeek[];
  note?: string;
}

export interface SlotBatchResult {
  created: number;
  skipped: number;
}

export interface AdminReservationView {
  id: number;
  code: string;
  status: ReservationStatus;
  statusLabel: string;
  expired: boolean;
  visitors: number;
  contactName: string;
  contactPhone: string;
  userId: number;
  userNickname: string;
  slotId: number;
  visitDate: LocalDate;
  startTime: LocalTime;
  endTime: LocalTime;
  createdAt: LocalDateTime;
  cancelledAt: LocalDateTime | null;
  verifiedAt: LocalDateTime | null;
  verifiedByName: string | null;
}

export interface VerifyRequest {
  code: string;
}

// ========== 统计 ==========
export interface ContentStatsView {
  type: ContentType;
  typeLabel: string;
  total: number;
  byStatus: NamedCount[];
}

export interface AdminOverviewView {
  contents: ContentStatsView[];
  pendingAudits: number;
  totalUsers: number;
  newUsers7d: number;
  usersByRole: NamedCount[];
  commentsByStatus: NamedCount[];
  favorites: number;
  todayBookings: number;
  todayVisitors: number;
}

export interface AuditTypeStat {
  type: ContentType;
  typeLabel: string;
  pending: number;
  submitted: number;
  approved: number;
  rejected: number;
  offline: number;
  approvalRate: number | null;
}

export interface AuditDailyStat {
  date: LocalDate;
  submitted: number;
  approved: number;
  rejected: number;
  offline: number;
}

export interface AuditStatsView {
  from: LocalDate;
  to: LocalDate;
  byAction: NamedCount[];
  byType: AuditTypeStat[];
  daily: AuditDailyStat[];
}

export interface ReservationDailyStat {
  date: LocalDate;
  slots: number;
  capacity: number;
  bookings: number;
  visitors: number;
  verifiedVisitors: number;
  cancelledBookings: number;
}

export interface ReservationTrendView {
  from: LocalDate;
  to: LocalDate;
  bookings: number;
  visitors: number;
  verifiedVisitors: number;
  cancelledBookings: number;
  daily: ReservationDailyStat[];
}
