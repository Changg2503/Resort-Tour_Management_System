import {
  http,
  request,
  unwrap,
  TOKEN_KEY,
  USER_KEY,
  toApiError,
  saveSession,
  clearSession as clearStoredSession,
  refreshSession,
} from './http';
import type {
  BaseResponse,
  CurrentUser,
  LoginRequest,
  LoginResponse,
  RegisterRequest,
  RegisterResponse,
  ResendVerificationResponse,
  VerifyEmailResponse,
  ForgotPasswordResponse,
} from '../types';

/* =========================================================================
 * AuthController — /api/auth  (permitAll, rate limit 100 req/phút/IP)
 *   POST /api/auth/register            -> 201 BaseResponse<RegisterResponse> (không cấp JWT)
 *   POST /api/auth/verify-email        -> BaseResponse<VerifyEmailResponse>  (400 sai, 410 hết hạn)
 *   POST /api/auth/resend-verification -> BaseResponse<ResendVerificationResponse> (luôn 200)
 *   POST /api/auth/forgot-password     -> BaseResponse<ForgotPasswordResponse> (luôn 200, gửi mật khẩu tạm qua email)
 *   POST /api/auth/login               -> BaseResponse<LoginResponse> + cookie HttpOnly refresh_token
 *   POST /api/auth/refresh             -> BaseResponse<LoginResponse> + cookie mới (rotation)
 *   POST /api/auth/logout              -> BaseResponse<Void> (thu hồi refresh + xóa cookie)
 * ======================================================================= */

export function clearSession() {
  clearStoredSession();
}

export function getStoredUser(): CurrentUser | null {
  const raw = localStorage.getItem(USER_KEY);
  if (!raw) return null;
  try {
    return JSON.parse(raw) as CurrentUser;
  } catch {
    return null;
  }
}

export function getAccessToken(): string | null {
  return localStorage.getItem(TOKEN_KEY);
}

export const authService = {
  /**
   * Đăng ký tài khoản khách (GUEST). KHÔNG tự đăng nhập: tài khoản ở trạng thái chờ xác thực email (BR-BIZ-04).
   */
  async register(payload: RegisterRequest): Promise<RegisterResponse> {
    return request<RegisterResponse>({
      url: '/auth/register',
      method: 'POST',
      data: payload,
    });
  },

  /** Xác thực email bằng token trong link. */
  async verifyEmail(token: string): Promise<VerifyEmailResponse> {
    return request<VerifyEmailResponse>({
      url: '/auth/verify-email',
      method: 'POST',
      data: { token },
    });
  },

  /** Gửi lại email xác thực (backend luôn trả cùng một thông báo). */
  async resendVerification(email: string): Promise<ResendVerificationResponse> {
    return request<ResendVerificationResponse>({
      url: '/auth/resend-verification',
      method: 'POST',
      data: { email: email.trim() },
    });
  },

  /** Quên mật khẩu: hệ thống gửi mật khẩu tạm ngẫu nhiên tới email (backend luôn trả cùng một thông báo). */
  async forgotPassword(email: string): Promise<ForgotPasswordResponse> {
    return request<ForgotPasswordResponse>({
      url: '/auth/forgot-password',
      method: 'POST',
      data: { email: email.trim() },
    });
  },

  /**
   * Đăng nhập. Lỗi: 401 sai thông tin, 423 tài khoản bị khóa, 403 chưa xác thực email / bị vô hiệu hóa
   * (ApiError.code = HTTP status, ApiError.data = mã lỗi).
   */
  async login(payload: LoginRequest): Promise<CurrentUser> {
    let body: BaseResponse<LoginResponse>;
    try {
      const res = await http.post<BaseResponse<LoginResponse>>('/auth/login', {
        email: payload.email.trim(),
        password: payload.password,
      });
      body = res.data;
    } catch (err) {
      throw toApiError(err);
    }
    return saveSession(unwrap<LoginResponse>(body));
  },

  /** Dùng cookie refresh_token để lấy access token mới (khôi phục phiên khi tải lại trang). */
  async refresh(): Promise<CurrentUser> {
    try {
      return await refreshSession();
    } catch (err) {
      throw toApiError(err);
    }
  },

  /** Đăng xuất: backend blacklist access token + thu hồi refresh token + xóa cookie; sau đó xoá localStorage. */
  async logout(): Promise<void> {
    try {
      await http.post('/auth/logout');
    } catch {
      /* mất mạng: vẫn xoá phiên phía client */
    } finally {
      clearStoredSession();
    }
  },
};

export default authService;
