import axios, { AxiosError, AxiosRequestConfig } from 'axios';
import { Result } from './types';

/** 业务/HTTP 错误，携带后端返回的 code */
export class ApiError extends Error {
  code: number;
  constructor(message: string, code: number) {
    super(message);
    this.name = 'ApiError';
    this.code = code;
  }
}

const api = axios.create({
  baseURL: '/api',
  timeout: 30000,
});

api.interceptors.request.use((config) => {
  const token = getToken();
  if (token) {
    config.headers.Authorization = `Bearer ${token}`;
  }
  return config;
});

function isAuthEntry(url?: string): boolean {
  return !!url && (url.includes('/auth/login') || url.includes('/auth/register'));
}

api.interceptors.response.use(
  (response) => {
    const body = response.data as Result<unknown>;
    // 统一解包 Result：code !== 0 视为失败
    if (body && typeof body === 'object' && 'code' in body && body.code !== 0) {
      return Promise.reject(new ApiError(body.message || '请求失败', body.code));
    }
    return response;
  },
  (error: AxiosError<Result>) => {
    if (error.response) {
      const { status, data, config } = error.response;
      const code = data?.code || status;
      const message = data?.message || defaultMessage(status);

      if (code === 401 && !isAuthEntry(config.url)) {
        clearToken();
        if (typeof window !== 'undefined' && !window.location.pathname.startsWith('/login')) {
          const redirect = window.location.pathname + window.location.search;
          // 会话过期需要整页跳转以清空内存状态，拦截器运行在 React 树之外，无法使用 router
          // eslint-disable-next-line @next/next/no-location-assign-relative-destination
          window.location.href = '/login?redirect=' + encodeURIComponent(redirect);
        }
      }
      return Promise.reject(new ApiError(message, code));
    }
    if (error.code === 'ECONNABORTED') {
      return Promise.reject(new ApiError('请求超时，请稍后重试', 408));
    }
    return Promise.reject(new ApiError('网络错误，请检查网络连接', 0));
  }
);

function defaultMessage(status: number): string {
  switch (status) {
    case 400:
      return '请求参数有误';
    case 401:
      return '请先登录';
    case 403:
      return '无权限执行该操作';
    case 404:
      return '资源不存在';
    case 409:
      return '操作冲突，请刷新后重试';
    case 413:
      return '文件过大';
    case 500:
      return '服务器内部错误';
    case 503:
      return '存储服务暂不可用，请稍后重试';
    default:
      return '请求失败';
  }
}

// ========== Token 管理 ==========
const TOKEN_KEY = 'auth_token';
const USER_KEY = 'current_user';

export function getToken(): string | null {
  if (typeof window === 'undefined') return null;
  return localStorage.getItem(TOKEN_KEY);
}

export function setToken(token: string): void {
  if (typeof window === 'undefined') return;
  localStorage.setItem(TOKEN_KEY, token);
}

export function clearToken(): void {
  if (typeof window === 'undefined') return;
  localStorage.removeItem(TOKEN_KEY);
  localStorage.removeItem(USER_KEY);
}

export function getStoredUser<T = unknown>(): T | null {
  if (typeof window === 'undefined') return null;
  const raw = localStorage.getItem(USER_KEY);
  if (!raw) return null;
  try {
    return JSON.parse(raw) as T;
  } catch {
    return null;
  }
}

export function setStoredUser(user: unknown): void {
  if (typeof window === 'undefined') return;
  localStorage.setItem(USER_KEY, JSON.stringify(user));
}

// ========== 通用请求 ==========
export async function request<T = unknown>(config: AxiosRequestConfig): Promise<T> {
  const response = await api.request<Result<T>>(config);
  const body = response.data;
  return body.data as T;
}

export function get<T = unknown>(url: string, params?: Record<string, unknown>): Promise<T> {
  return request<T>({ method: 'GET', url, params: cleanParams(params) });
}

export function post<T = unknown>(url: string, data?: unknown): Promise<T> {
  return request<T>({ method: 'POST', url, data });
}

export function put<T = unknown>(url: string, data?: unknown): Promise<T> {
  return request<T>({ method: 'PUT', url, data });
}

export function del<T = unknown>(url: string): Promise<T> {
  return request<T>({ method: 'DELETE', url });
}

export function upload<T = unknown>(url: string, formData: FormData): Promise<T> {
  return request<T>({
    method: 'POST',
    url,
    data: formData,
    headers: { 'Content-Type': 'multipart/form-data' },
    timeout: 120000,
  });
}

/** 去掉 undefined / null / 空字符串 参数，避免后端类型转换报错 */
function cleanParams(params?: Record<string, unknown>): Record<string, unknown> | undefined {
  if (!params) return undefined;
  const result: Record<string, unknown> = {};
  for (const [key, value] of Object.entries(params)) {
    if (value !== undefined && value !== null && value !== '') {
      result[key] = value;
    }
  }
  return result;
}

export default api;
