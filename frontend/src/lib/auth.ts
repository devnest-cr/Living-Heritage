import {
  ChangePasswordRequest,
  LoginRequest,
  LoginResponse,
  RegisterRequest,
  Role,
  UserInfo,
} from './types';
import {
  clearToken,
  get,
  getStoredUser,
  getToken,
  post,
  put,
  setStoredUser,
  setToken,
} from './api';

export const AUTH_EVENT = 'heritage-auth-change';

function emitAuthChange(): void {
  if (typeof window !== 'undefined') {
    window.dispatchEvent(new Event(AUTH_EVENT));
  }
}

export async function login(data: LoginRequest): Promise<LoginResponse> {
  const response = await post<LoginResponse>('/auth/login', data);
  setToken(response.token);
  setStoredUser(response.user);
  emitAuthChange();
  return response;
}

export async function register(data: RegisterRequest): Promise<LoginResponse> {
  const response = await post<LoginResponse>('/auth/register', data);
  setToken(response.token);
  setStoredUser(response.user);
  emitAuthChange();
  return response;
}

export function logout(): void {
  clearToken();
  emitAuthChange();
  if (typeof window !== 'undefined') {
    // 退出登录需要整页跳转，清空所有客户端状态；调用方可能不在 React 树内
    // eslint-disable-next-line @next/next/no-location-assign-relative-destination
    window.location.href = '/';
  }
}

export function getCurrentUser(): UserInfo | null {
  return getStoredUser<UserInfo>();
}

export async function fetchCurrentUser(): Promise<UserInfo> {
  const user = await get<UserInfo>('/auth/me');
  setStoredUser(user);
  emitAuthChange();
  return user;
}

export async function changePassword(data: ChangePasswordRequest): Promise<LoginResponse> {
  const response = await put<LoginResponse>('/auth/password', data);
  setToken(response.token);
  setStoredUser(response.user);
  emitAuthChange();
  return response;
}

export function isLoggedIn(): boolean {
  return !!getToken() && !!getStoredUser<UserInfo>();
}

export function hasRole(...roles: Role[]): boolean {
  const user = getCurrentUser();
  return !!user && roles.includes(user.role);
}

export function isAdmin(): boolean {
  return hasRole('ADMIN');
}

export function isAuditor(): boolean {
  return hasRole('AUDITOR', 'ADMIN');
}

export function isEditor(): boolean {
  return hasRole('EDITOR');
}

/** 可进入后台的角色 */
export function isAdminStaff(): boolean {
  return hasRole('EDITOR', 'AUDITOR', 'ADMIN');
}
