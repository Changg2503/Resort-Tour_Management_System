/* ==========================================================================
 * Kiểu dữ liệu ánh xạ 1-1 với DTO / enum của backend Spring Boot
 * (com.dev.backend.dto.*.Nguoi Dung, AuthController, ...)
 * ========================================================================== */
import type { RoleCode } from './common.interface';

export const USER_STATUS = ['PENDING_VERIFICATION', 'ACTIVE', 'LOCKED', 'DISABLED', 'ANONYMIZED'] as const;
export type UserStatus = (typeof USER_STATUS)[number];

export interface RegisterRequest {
  email: string;
  password: string;
  fullName: string;
  phone?: string;
  /** Bắt buộc true — backend từ chối đăng ký nếu chưa đồng ý */
  acceptTerms: boolean;
  acceptPrivacyPolicy: boolean;
}

export interface LoginRequest {
  email: string;
  password: string;
}

export interface NguoiDungResponse {
  id: string;
  email: string;
  fullName: string;
  phone: string | null;
  status: UserStatus;
  roles: RoleCode[];
  createdAt?: string;
  /** UC03: phải đổi mật khẩu tạm trước khi dùng hệ thống */
  mustChangePassword?: boolean;
}

/** POST /api/auth/register -> 201 BaseResponse<RegisterResponse> (KHÔNG cấp JWT — BR-BIZ-04) */
export interface RegisterResponse {
  user: NguoiDungResponse | null;
  message: string;
  /** Chỉ có khi backend ở chế độ email=log (dev/demo) */
  devVerificationLink?: string | null;
}

/** POST /api/auth/verify-email -> BaseResponse<VerifyEmailResponse> */
export interface VerifyEmailResponse {
  userId: string;
  email: string;
  status: UserStatus;
  emailVerifiedAt: string | null;
}

/** POST /api/auth/forgot-password -> BaseResponse<ForgotPasswordResponse> (luôn 200, không lộ email tồn tại) */
export interface ForgotPasswordResponse {
  message: string;
}

/** POST /api/auth/resend-verification -> BaseResponse<ResendVerificationResponse> (luôn 200) */
export interface ResendVerificationResponse {
  message: string;
  devVerificationLink?: string | null;
}

/**
 * POST /api/auth/login | /api/auth/refresh -> BaseResponse<LoginResponse>.
 * Refresh token KHÔNG nằm trong body — backend đặt cookie HttpOnly `refresh_token` (BR-BIZ-03).
 */
export interface LoginResponse {
  accessToken: string;
  tokenType: string;
  /** Số giây sống của access token (900 = 15 phút) */
  expiresIn: number;
  email: string;
  fullName: string;
  phone: string | null;
  lastLoginAt: string | null;
  vaiTro: RoleCode[];
  mustChangePassword: boolean;
}

/** Mã lỗi backend đặt trong BaseResponse.data khi đăng nhập thất bại */
export type LoginErrorCode =
  | 'EMAIL_NOT_VERIFIED'
  | 'ACCOUNT_TEMP_LOCKED'
  | 'ACCOUNT_LOCKED'
  | 'ACCOUNT_DISABLED';

export interface UpdateNguoiDungRequest {
  email: string;
  password: string;
  fullName: string;
  phone?: string;
}

/* ---------------------- Người dùng đang đăng nhập ------------------------ */
export interface CurrentUser {
  id: string | null;
  email: string;
  fullName: string;
  phone: string | null;
  roles: RoleCode[];
  /** UC03: true -> điều hướng /change-password */
  mustChangePassword?: boolean;
}
