import axios from 'axios';
import type { AxiosError, AxiosRequestConfig, InternalAxiosRequestConfig } from 'axios';
import type { BaseResponse, CurrentUser, LoginResponse } from '../types';
import { decodeJwt, isTokenExpired } from '../lib/jwt';

export const TOKEN_KEY = 'accessToken';
export const USER_KEY = 'currentUser';
/** Key cũ — refresh token giờ nằm trong cookie HttpOnly (BR-BIZ-03), chỉ còn dùng để dọn dữ liệu cũ. */
const LEGACY_REFRESH_TOKEN_KEY = 'refreshToken';

const BASE_URL = import.meta.env.VITE_API_BASE_URL ?? '/api';

/**
 * baseURL '/api' -> vite proxy chuyển tiếp sang http://localhost:8080/api
 * (xem server.proxy trong vite.config.ts). Khi build production, đặt
 * VITE_API_BASE_URL=https://domain-that/api trong file .env
 * withCredentials: gửi kèm cookie HttpOnly refresh_token (BR-BIZ-03).
 */
export const http = axios.create({
  baseURL: BASE_URL,
  headers: { 'Content-Type': 'application/json' },
  timeout: 20000,
  withCredentials: true,
});

/** Client riêng cho /auth/refresh: không qua interceptor để tránh vòng lặp 401 -> refresh -> 401. */
const refreshClient = axios.create({
  baseURL: BASE_URL,
  headers: { 'Content-Type': 'application/json' },
  timeout: 20000,
  withCredentials: true,
});

// Dọn refresh token cũ từng lưu trong localStorage (trước khi chuyển sang cookie HttpOnly)
try {
  localStorage.removeItem(LEGACY_REFRESH_TOKEN_KEY);
} catch {
  /* localStorage không khả dụng */
}

/* ---------------------------- Phiên đăng nhập ---------------------------- */

/** LoginResponse (login/refresh) -> CurrentUser; id lấy từ claim uid của access token. */
export function toCurrentUser(data: LoginResponse): CurrentUser {
  return {
    id: decodeJwt(data.accessToken)?.uid ?? null,
    email: data.email,
    fullName: data.fullName,
    phone: data.phone,
    roles: data.vaiTro ?? [],
    mustChangePassword: !!data.mustChangePassword,
  };
}

/** Lưu access token + thông tin user (KHÔNG lưu refresh token — nằm trong cookie HttpOnly). */
export function saveSession(data: LoginResponse): CurrentUser {
  const user = toCurrentUser(data);
  localStorage.setItem(TOKEN_KEY, data.accessToken);
  localStorage.setItem(USER_KEY, JSON.stringify(user));
  return user;
}

export function clearSession() {
  localStorage.removeItem(TOKEN_KEY);
  localStorage.removeItem(LEGACY_REFRESH_TOKEN_KEY);
  localStorage.removeItem(USER_KEY);
}

/* ------------- Refresh access token (1 lần, có hàng đợi) ----------------- */
let refreshPromise: Promise<CurrentUser> | null = null;

/**
 * Gọi POST /auth/refresh (cookie tự gửi kèm). Nhiều request cùng gặp 401 sẽ dùng chung 1 promise
 * -> chỉ 1 lần refresh (tránh xoay vòng token song song bị backend coi là dùng lại token — reuse detection).
 */
export function refreshSession(): Promise<CurrentUser> {
  if (!refreshPromise) {
    const tokenBefore = localStorage.getItem(TOKEN_KEY);
    refreshPromise = refreshClient
      .post<BaseResponse<LoginResponse>>('/auth/refresh')
      .then((res) => saveSession(unwrap<LoginResponse>(res.data)))
      .catch(async (err) => {
        // Nhiều tab: tab khác vừa xoay refresh token (backend trả 401 trong grace period) và đã lưu access token mới
        // vào localStorage dùng chung -> đợi chút rồi dùng lại phiên đó thay vì đăng xuất.
        await new Promise((r) => setTimeout(r, 500));
        const user = sessionUpdatedSince(tokenBefore);
        if (user) return user;
        throw err;
      })
      .finally(() => {
        refreshPromise = null;
      });
  }
  return refreshPromise;
}

/** Access token trong localStorage đã được tab khác thay mới (khác `oldToken`, còn hạn) -> user đã lưu. */
function sessionUpdatedSince(oldToken: string | null): CurrentUser | null {
  const current = localStorage.getItem(TOKEN_KEY);
  if (!current || current === oldToken || isTokenExpired(current)) return null;
  try {
    const raw = localStorage.getItem(USER_KEY);
    return raw ? (JSON.parse(raw) as CurrentUser) : null;
  } catch {
    return null;
  }
}

/* ------------- Request: tự động gắn Authorization: Bearer <token> -------- */
http.interceptors.request.use((config) => {
  const token = localStorage.getItem(TOKEN_KEY);
  if (token) config.headers.Authorization = `Bearer ${token}`;
  return config;
});

/** Các API xác thực: 401 của chúng là lỗi nghiệp vụ, không phải hết phiên. */
const NO_REFRESH_URLS = [
  '/auth/login',
  '/auth/register',
  '/auth/refresh',
  '/auth/logout',
  '/auth/verify-email',
  '/auth/resend-verification',
];

type RetriableConfig = InternalAxiosRequestConfig & { _retried?: boolean };

/* ------- Response: 401 -> refresh 1 lần rồi gọi lại; thất bại -> /login ------- */
http.interceptors.response.use(
  (res) => res,
  async (error: AxiosError) => {
    const status = error.response?.status;
    const config = error.config as RetriableConfig | undefined;
    const url = config?.url ?? '';
    const isAuthCall = NO_REFRESH_URLS.some((u) => url.includes(u));

    if (status === 401 && config && !isAuthCall) {
      if (!config._retried) {
        config._retried = true;
        try {
          // Tab khác đã refresh trong lúc request này đang chạy -> dùng luôn token mới, không refresh lại
          const usedToken = String(config.headers.Authorization ?? '').replace(/^Bearer /, '') || null;
          if (!sessionUpdatedSince(usedToken)) await refreshSession();
          config.headers.Authorization = `Bearer ${localStorage.getItem(TOKEN_KEY)}`;
          return http.request(config);
        } catch {
          /* refresh thất bại -> xử lý như hết phiên bên dưới */
        }
      }
      clearSession();
      if (!window.location.pathname.startsWith('/login')) {
        window.location.href = '/login?expired=1';
      }
    }
    // s2: tài khoản phải đổi mật khẩu tạm (MustChangePasswordInterceptor ở backend) -> chuyển trang đổi mật khẩu
    if (status === 403 && (error.response?.data as ErrorBody | undefined)?.data === 'PASSWORD_CHANGE_REQUIRED') {
      if (!window.location.pathname.startsWith('/change-password')) {
        window.location.href = '/change-password';
      }
    }
    return Promise.reject(error);
  }
);

/**
 * Lỗi nghiệp vụ từ backend: HTTP status thật (400/401/403/409/410/423/429...) + BaseResponse{code,msg,data}.
 * `data` có thể là mã lỗi (vd 'EMAIL_NOT_VERIFIED', 'ACCOUNT_TEMP_LOCKED').
 */
export class ApiError extends Error {
  code: number;
  fieldErrors: Record<string, string>;
  data: unknown;

  constructor(message: string, code: number, fieldErrors: Record<string, string> = {}, data: unknown = null) {
    super(message);
    this.name = 'ApiError';
    this.code = code;
    this.fieldErrors = fieldErrors;
    this.data = data;
  }
}

/** Bóc BaseResponse<T> -> T, ném ApiError nếu code không phải 2xx. */
export function unwrap<T>(body: BaseResponse<T>): T {
  if (body == null) throw new ApiError('Máy chủ không trả về dữ liệu', 500);
  if (body.code >= 200 && body.code < 300) return body.data;
  throw new ApiError(body.msg || 'Có lỗi xảy ra', body.code, {}, body.data);
}

/** Gọi API và bóc luôn BaseResponse. */
export async function request<T>(config: AxiosRequestConfig): Promise<T> {
  try {
    const res = await http.request<BaseResponse<T>>(config);
    return unwrap<T>(res.data);
  } catch (err) {
    throw toApiError(err);
  }
}

/* --------------------------- Xử lý lỗi chung ---------------------------- */
interface ErrorBody {
  status?: number;
  message?: string;
  msg?: string;
  errors?: Record<string, string>;
  data?: unknown;
}

export function toApiError(err: unknown): ApiError {
  if (err instanceof ApiError) return err;

  if (axios.isAxiosError(err)) {
    if (!err.response) {
      return new ApiError('Không kết nối được máy chủ. Kiểm tra backend đã chạy ở cổng 8080 chưa.', 0);
    }
    const status = err.response.status;
    const body = err.response.data as ErrorBody | undefined;
    const message =
      body?.message ??
      body?.msg ??
      (status === 403
        ? 'Bạn không có quyền thực hiện thao tác này'
        : status === 401
          ? 'Phiên đăng nhập đã hết hạn'
          : status === 429
            ? 'Quá nhiều yêu cầu, vui lòng thử lại sau'
            : 'Có lỗi xảy ra');
    return new ApiError(message, status, body?.errors ?? {}, body?.data ?? null);
  }

  if (err instanceof Error) return new ApiError(err.message, 500);
  return new ApiError('Có lỗi xảy ra', 500);
}

/** Lấy message để hiển thị cho người dùng. */
export function getErrorMessage(err: unknown): string {
  return toApiError(err).message;
}

/** Lấy lỗi validation theo từng trường (từ GlobalExceptionHandler). */
export function getFieldErrors(err: unknown): Record<string, string> {
  return toApiError(err).fieldErrors;
}

export default http;
