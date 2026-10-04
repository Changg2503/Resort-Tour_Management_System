import { createContext, useCallback, useEffect, useMemo, useState } from 'react';
import type { ReactNode } from 'react';
import { authService, clearSession, getAccessToken, getStoredUser } from '../services/authService';
import { isTokenExpired } from '../lib/jwt';
import type { CurrentUser, LoginRequest, RegisterRequest, RegisterResponse, RoleCode } from '../types';

export interface AuthContextValue {
  user: CurrentUser | null;
  loading: boolean;
  isAuthenticated: boolean;
  /** true khi user có ít nhất 1 trong các vai trò truyền vào */
  hasRole: (...roles: RoleCode[]) => boolean;
  /** RECEPTIONIST / MANAGER / ADMIN -> được vào khu quản trị */
  isStaff: boolean;
  login: (payload: LoginRequest) => Promise<CurrentUser>;
  /** Đăng ký KHÔNG đăng nhập luôn — phải xác thực email trước (BR-BIZ-04) */
  register: (payload: RegisterRequest) => Promise<RegisterResponse>;
  logout: () => Promise<void>;
  setUser: (user: CurrentUser) => void;
}

// eslint-disable-next-line react-refresh/only-export-components
export const AuthContext = createContext<AuthContextValue | null>(null);

const STAFF_ROLES: RoleCode[] = ['RECEPTIONIST', 'FNB_STAFF', 'MANAGER', 'ADMIN'];

/** Phiên còn access token hợp lệ -> dùng ngay user đã lưu. */
function initialUser(): CurrentUser | null {
  const token = getAccessToken();
  return token && !isTokenExpired(token) ? getStoredUser() : null;
}

/** Access token hết hạn/mất nhưng còn dấu vết phiên -> thử refresh bằng cookie HttpOnly (BR-BIZ-03). */
function needsRefresh(): boolean {
  const token = getAccessToken();
  if (token && !isTokenExpired(token)) return false;
  return !!token || !!getStoredUser();
}

export function AuthProvider({ children }: { children: ReactNode }) {
  const [user, setUserState] = useState<CurrentUser | null>(initialUser);
  const [loading, setLoading] = useState<boolean>(needsRefresh);

  // Khôi phục phiên khi tải lại trang: access token (15 phút) hết hạn -> gọi /auth/refresh 1 lần
  useEffect(() => {
    if (!loading) return;
    let cancelled = false;
    authService
      .refresh()
      .then((next) => {
        if (!cancelled) setUserState(next);
      })
      .catch(() => {
        clearSession();
        if (!cancelled) setUserState(null);
      })
      .finally(() => {
        if (!cancelled) setLoading(false);
      });
    return () => {
      cancelled = true;
    };
    // chỉ chạy 1 lần khi mount
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, []);

  const setUser = useCallback((next: CurrentUser) => {
    setUserState(next);
    localStorage.setItem('currentUser', JSON.stringify(next));
  }, []);

  const login = useCallback(async (payload: LoginRequest) => {
    const next = await authService.login(payload);
    setUserState(next);
    return next;
  }, []);

  const register = useCallback((payload: RegisterRequest) => authService.register(payload), []);

  const logout = useCallback(async () => {
    await authService.logout();
    setUserState(null);
  }, []);

  const value = useMemo<AuthContextValue>(() => {
    const roles = user?.roles ?? [];
    const hasRole = (...wanted: RoleCode[]) => wanted.some((r) => roles.includes(r));
    return {
      user,
      loading,
      isAuthenticated: !!user,
      hasRole,
      isStaff: STAFF_ROLES.some((r) => roles.includes(r)),
      login,
      register,
      logout,
      setUser,
    };
  }, [user, loading, login, register, logout, setUser]);

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}
