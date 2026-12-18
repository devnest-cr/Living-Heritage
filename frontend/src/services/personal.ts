import { del, get, post } from '../lib/api';
import {
  CommentStatus,
  CommentView,
  ContentType,
  FavoriteStatusView,
  FavoriteView,
  MyCommentView,
  PageResult,
  ReservationRequest,
  ReservationStatus,
  ReservationView,
  SlotView,
} from '../lib/types';

// ---------- 收藏 ----------
export function getFavoriteStatus(
  type: ContentType,
  targetId: number
): Promise<FavoriteStatusView> {
  return get('/favorites/status', { type, targetId });
}

export function addFavorite(type: ContentType, targetId: number): Promise<FavoriteStatusView> {
  return post('/favorites', { type, targetId });
}

export function removeFavorite(type: ContentType, targetId: number): Promise<FavoriteStatusView> {
  return del(`/favorites/${type}/${targetId}`);
}

export function getMyFavorites(params: {
  type?: ContentType | '';
  page?: number;
  size?: number;
} = {}): Promise<PageResult<FavoriteView>> {
  return get('/favorites/mine', { ...params });
}

// ---------- 评论 ----------
export function getComments(params: {
  type: ContentType;
  targetId: number;
  page?: number;
  size?: number;
}): Promise<PageResult<CommentView>> {
  return get('/comments', { ...params });
}

export function postComment(data: {
  type: ContentType;
  targetId: number;
  content: string;
}): Promise<CommentView> {
  return post('/comments', data);
}

export function deleteComment(id: number): Promise<void> {
  return del(`/comments/${id}`);
}

export function getMyComments(params: { page?: number; size?: number } = {}): Promise<
  PageResult<MyCommentView>
> {
  return get('/comments/mine', { ...params });
}

// ---------- 预约时段（公开） ----------
export function getSlots(params: { from?: string; to?: string } = {}): Promise<SlotView[]> {
  return get('/slots', { ...params });
}

// ---------- 我的预约 ----------
export function bookReservation(data: ReservationRequest): Promise<ReservationView> {
  return post('/reservations', data);
}

export function getMyReservations(params: {
  status?: ReservationStatus | '';
  page?: number;
  size?: number;
} = {}): Promise<PageResult<ReservationView>> {
  return get('/reservations/mine', { ...params });
}

export function cancelReservation(id: number): Promise<ReservationView> {
  return post(`/reservations/${id}/cancel`);
}

// 导出部分类型给页面用
export type { CommentStatus };
