import { get } from '../lib/api';
import {
  CategoryView,
  DistributionView,
  ExhibitionCardView,
  ExhibitionDetailView,
  HeritageLevel,
  InheritorCardView,
  InheritorDetailView,
  ItemCardView,
  ItemDetailView,
  PageResult,
  PublicOverviewView,
  RankingView,
} from '../lib/types';

// ---------- 分类 ----------
export function getCategories(): Promise<CategoryView[]> {
  return get('/categories');
}

// ---------- 展品 ----------
export interface ItemListParams {
  keyword?: string;
  category?: number | string;
  level?: HeritageLevel | '';
  region?: string;
  sort?: 'latest' | 'popular';
  page?: number;
  size?: number;
}

export function getItems(params: ItemListParams = {}): Promise<PageResult<ItemCardView>> {
  return get('/items', { ...params });
}

export function getItem(id: number): Promise<ItemDetailView> {
  return get(`/items/${id}`);
}

// ---------- 传承人 ----------
export interface InheritorListParams {
  keyword?: string;
  level?: HeritageLevel | '';
  region?: string;
  itemId?: number;
  sort?: 'latest' | 'popular';
  page?: number;
  size?: number;
}

export function getInheritors(
  params: InheritorListParams = {}
): Promise<PageResult<InheritorCardView>> {
  return get('/inheritors', { ...params });
}

export function getInheritor(id: number): Promise<InheritorDetailView> {
  return get(`/inheritors/${id}`);
}

// ---------- 展览 ----------
export interface ExhibitionListParams {
  keyword?: string;
  sort?: 'latest' | 'popular';
  page?: number;
  size?: number;
}

export function getExhibitions(
  params: ExhibitionListParams = {}
): Promise<PageResult<ExhibitionCardView>> {
  return get('/exhibitions', { ...params });
}

export function getExhibition(id: number): Promise<ExhibitionDetailView> {
  return get(`/exhibitions/${id}`);
}

// ---------- 公开统计 ----------
export function getPublicOverview(): Promise<PublicOverviewView> {
  return get('/stats/public/overview');
}

export function getRanking(params: { type?: string; limit?: number } = {}): Promise<RankingView[]> {
  return get('/stats/public/ranking', { ...params });
}

export function getDistribution(): Promise<DistributionView> {
  return get('/stats/public/distribution');
}
