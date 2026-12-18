import { get, post, request } from '../lib/api';
import {
  AdminCategoryView,
  AdminCommentView,
  AdminExhibitionDetail,
  AdminExhibitionView,
  AdminInheritorDetail,
  AdminInheritorView,
  AdminItemDetail,
  AdminItemView,
  AdminOverviewView,
  AdminReservationView,
  AdminSlotView,
  AdminUserView,
  AuditDetailView,
  AuditLogView,
  AuditStatsView,
  AuditTaskView,
  CategoryRequest,
  CommentStatus,
  ContentStatus,
  ContentType,
  CreateUserRequest,
  ExhibitionRequest,
  HeritageLevel,
  InheritorRequest,
  ItemRequest,
  MediaView,
  PageResult,
  ReasonRequest,
  ReservationStatus,
  ReservationTrendView,
  Role,
  SlotBatchRequest,
  SlotBatchResult,
  SlotRequest,
  VerifyRequest,
} from '../lib/types';

// ============================================================
// 内容后台（展品 / 传承人 / 展览共用）
// ============================================================
const TYPE_PATH: Record<ContentType, string> = {
  ITEM: 'items',
  INHERITOR: 'inheritors',
  EXHIBITION: 'exhibitions',
};

export function getAdminContentList<T>(
  type: ContentType,
  params: Record<string, unknown>
): Promise<PageResult<T>> {
  return get(`/admin/${TYPE_PATH[type]}`, params);
}

export function getAdminContent<T>(type: ContentType, id: number): Promise<T> {
  return get(`/admin/${TYPE_PATH[type]}/${id}`);
}

export function createAdminContent<T>(type: ContentType, data: unknown): Promise<T> {
  return post(`/admin/${TYPE_PATH[type]}`, data);
}

export function updateAdminContent<T>(type: ContentType, id: number, data: unknown): Promise<T> {
  return request<T>({ method: 'PUT', url: `/admin/${TYPE_PATH[type]}/${id}`, data });
}

export function submitAdminContent<T>(type: ContentType, id: number): Promise<T> {
  return post(`/admin/${TYPE_PATH[type]}/${id}/submit`);
}

export function offlineAdminContent<T>(
  type: ContentType,
  id: number,
  reason?: string
): Promise<T> {
  return post(`/admin/${TYPE_PATH[type]}/${id}/offline`, reason ? { reason } : {});
}

export function deleteAdminContent(type: ContentType, id: number): Promise<void> {
  return request<void>({ method: 'DELETE', url: `/admin/${TYPE_PATH[type]}/${id}` });
}

export function getContentAuditLogs(type: ContentType, id: number): Promise<AuditLogView[]> {
  return get(`/admin/${TYPE_PATH[type]}/${id}/audit-logs`);
}

// 类型化封装
export function getAdminItems(params: {
  keyword?: string;
  status?: ContentStatus | '';
  category?: number | string;
  page?: number;
  size?: number;
}): Promise<PageResult<AdminItemView>> {
  return getAdminContentList<AdminItemView>('ITEM', { ...params });
}

export function getAdminItem(id: number): Promise<AdminItemDetail> {
  return getAdminContent<AdminItemDetail>('ITEM', id);
}

export function createItem(data: ItemRequest): Promise<AdminItemDetail> {
  return createAdminContent<AdminItemDetail>('ITEM', data);
}

export function updateItem(id: number, data: ItemRequest): Promise<AdminItemDetail> {
  return updateAdminContent<AdminItemDetail>('ITEM', id, data);
}

export function getAdminInheritors(params: {
  keyword?: string;
  status?: ContentStatus | '';
  level?: HeritageLevel | '';
  page?: number;
  size?: number;
}): Promise<PageResult<AdminInheritorView>> {
  return getAdminContentList<AdminInheritorView>('INHERITOR', { ...params });
}

export function getAdminInheritor(id: number): Promise<AdminInheritorDetail> {
  return getAdminContent<AdminInheritorDetail>('INHERITOR', id);
}

export function createInheritor(data: InheritorRequest): Promise<AdminInheritorDetail> {
  return createAdminContent<AdminInheritorDetail>('INHERITOR', data);
}

export function updateInheritor(
  id: number,
  data: InheritorRequest
): Promise<AdminInheritorDetail> {
  return updateAdminContent<AdminInheritorDetail>('INHERITOR', id, data);
}

export function getAdminExhibitions(params: {
  keyword?: string;
  status?: ContentStatus | '';
  page?: number;
  size?: number;
}): Promise<PageResult<AdminExhibitionView>> {
  return getAdminContentList<AdminExhibitionView>('EXHIBITION', { ...params });
}

export function getAdminExhibition(id: number): Promise<AdminExhibitionDetail> {
  return getAdminContent<AdminExhibitionDetail>('EXHIBITION', id);
}

export function createExhibition(data: ExhibitionRequest): Promise<AdminExhibitionDetail> {
  return createAdminContent<AdminExhibitionDetail>('EXHIBITION', data);
}

export function updateExhibition(
  id: number,
  data: ExhibitionRequest
): Promise<AdminExhibitionDetail> {
  return updateAdminContent<AdminExhibitionDetail>('EXHIBITION', id, data);
}

// ============================================================
// 审核台（AUDITOR / ADMIN）
// ============================================================
export function getPendingAudits(params: {
  type?: ContentType;
  keyword?: string;
  page?: number;
  size?: number;
}): Promise<PageResult<AuditTaskView>> {
  return get('/admin/audits/pending', { ...params });
}

export function getAuditLogs(params: {
  type?: ContentType | '';
  contentId?: number | '';
  action?: string;
  page?: number;
  size?: number;
}): Promise<PageResult<AuditLogView>> {
  return get('/admin/audits/logs', { ...params });
}

export function getAuditDetail(type: ContentType, id: number): Promise<AuditDetailView> {
  return get(`/admin/audits/${type}/${id}`);
}

export function approveAudit(
  type: ContentType,
  id: number,
  data: { version: number; reason?: string }
): Promise<AuditDetailView> {
  return post(`/admin/audits/${type}/${id}/approve`, data);
}

export function rejectAudit(
  type: ContentType,
  id: number,
  data: { version: number; reason: string }
): Promise<AuditDetailView> {
  return post(`/admin/audits/${type}/${id}/reject`, data);
}

// ============================================================
// 评论管理（AUDITOR / ADMIN）
// ============================================================
export function getAdminComments(params: {
  type?: ContentType | '';
  targetId?: number | '';
  status?: CommentStatus | '';
  keyword?: string;
  page?: number;
  size?: number;
}): Promise<PageResult<AdminCommentView>> {
  return get('/admin/comments', { ...params });
}

export function hideComment(id: number, reason?: string): Promise<AdminCommentView> {
  return post(`/admin/comments/${id}/hide`, reason ? { reason } : {});
}

export function showComment(id: number): Promise<AdminCommentView> {
  return post(`/admin/comments/${id}/show`);
}

export function deleteAdminComment(id: number): Promise<void> {
  return request<void>({ method: 'DELETE', url: `/admin/comments/${id}` });
}

// ============================================================
// 用户管理（ADMIN）
// ============================================================
export function getAdminUsers(params: {
  keyword?: string;
  role?: Role | '';
  enabled?: boolean | string;
  page?: number;
  size?: number;
}): Promise<PageResult<AdminUserView>> {
  return get('/admin/users', { ...params });
}

export function getAdminUser(id: number): Promise<AdminUserView> {
  return get(`/admin/users/${id}`);
}

export function createUser(data: CreateUserRequest): Promise<AdminUserView> {
  return post('/admin/users', data);
}

export function updateUserRole(id: number, role: Role): Promise<AdminUserView> {
  return request<AdminUserView>({ method: 'PUT', url: `/admin/users/${id}/role`, data: { role } });
}

export function updateUserStatus(id: number, enabled: boolean): Promise<AdminUserView> {
  return request<AdminUserView>({
    method: 'PUT',
    url: `/admin/users/${id}/status`,
    data: { enabled },
  });
}

export function resetUserPassword(id: number, newPassword: string): Promise<void> {
  return request<void>({
    method: 'PUT',
    url: `/admin/users/${id}/password`,
    data: { newPassword },
  });
}

// ============================================================
// 分类字典（ADMIN）
// ============================================================
export function getAdminCategories(): Promise<AdminCategoryView[]> {
  return get('/admin/categories');
}

export function createCategory(data: CategoryRequest): Promise<AdminCategoryView> {
  return post('/admin/categories', data);
}

export function updateCategory(id: number, data: CategoryRequest): Promise<AdminCategoryView> {
  return request<AdminCategoryView>({ method: 'PUT', url: `/admin/categories/${id}`, data });
}

export function updateCategoryStatus(id: number, enabled: boolean): Promise<AdminCategoryView> {
  return request<AdminCategoryView>({
    method: 'PUT',
    url: `/admin/categories/${id}/status`,
    data: { enabled },
  });
}

export function deleteCategory(id: number): Promise<void> {
  return request<void>({ method: 'DELETE', url: `/admin/categories/${id}` });
}

// ============================================================
// 预约时段（ADMIN）
// ============================================================
export function getAdminSlots(params: {
  from?: string;
  to?: string;
  page?: number;
  size?: number;
} = {}): Promise<PageResult<AdminSlotView>> {
  return get('/admin/slots', { ...params });
}

export function createAdminSlot(data: SlotRequest): Promise<AdminSlotView> {
  return post('/admin/slots', data);
}

export function updateAdminSlot(id: number, data: SlotRequest): Promise<AdminSlotView> {
  return request<AdminSlotView>({ method: 'PUT', url: `/admin/slots/${id}`, data });
}

export function deleteAdminSlot(id: number): Promise<void> {
  return request<void>({ method: 'DELETE', url: `/admin/slots/${id}` });
}

export function batchCreateSlots(data: SlotBatchRequest): Promise<SlotBatchResult> {
  return post('/admin/slots/batch', data);
}

// ============================================================
// 预约管理与核销（ADMIN）
// ============================================================
export function getAdminReservations(params: {
  date?: string;
  slotId?: number | string;
  status?: ReservationStatus | '';
  keyword?: string;
  page?: number;
  size?: number;
}): Promise<PageResult<AdminReservationView>> {
  return get('/admin/reservations', { ...params });
}

export function verifyReservation(code: string): Promise<AdminReservationView> {
  const data: VerifyRequest = { code };
  return post('/admin/reservations/verify', data);
}

// ============================================================
// 数据看板（ADMIN）
// ============================================================
export function getAdminOverview(): Promise<AdminOverviewView> {
  return get('/admin/stats/overview');
}

export function getAuditStats(params: { from?: string; to?: string } = {}): Promise<AuditStatsView> {
  return get('/admin/stats/audits', { ...params });
}

export function getReservationTrend(
  params: { from?: string; to?: string } = {}
): Promise<ReservationTrendView> {
  return get('/admin/stats/reservations', { ...params });
}

export type { MediaView, ReasonRequest };
