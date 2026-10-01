/* ==========================================================================
 * UC03 — Quản lý tài khoản nhân viên + API "của tôi" (/api/user/me)
 * Ánh xạ 1-1 với DTO backend: StaffResponse, StaffCreateRequest, ChangePasswordRequest...
 * ========================================================================== */
import type { NguoiDungResponse } from './auth.interface';

/** Trạng thái tài khoản (backend UserStatus, gồm DISABLED do Admin vô hiệu hóa). */
export type AccountStatus = 'PENDING_VERIFICATION' | 'ACTIVE' | 'LOCKED' | 'DISABLED' | 'ANONYMIZED';

/** Vai trò nhân viên gán được (GUEST không phải staff). */
export const STAFF_ROLE_CODES = ['RECEPTIONIST', 'FNB_STAFF', 'TOUR_GUIDE', 'MANAGER', 'ADMIN'] as const;
export type StaffRoleCode = (typeof STAFF_ROLE_CODES)[number];

/** BR03-3: MANAGER chỉ tạo/gán các vai trò này. */
export const MANAGER_ASSIGNABLE_ROLES: StaffRoleCode[] = ['RECEPTIONIST', 'FNB_STAFF', 'TOUR_GUIDE'];

export interface StaffResponse {
  id: string;
  email: string;
  fullName: string;
  phone: string | null;
  status: AccountStatus;
  role: StaffRoleCode | null;
  lastLoginAt: string | null;
  lockedUntil: string | null;
  mustChangePassword: boolean;
  createdAt: string | null;
  /** Chỉ có ở dev mode (app.mail.mode=log) */
  temporaryPassword?: string;
  /** Tạo mới / reset: false = gửi email mật khẩu tạm thất bại (tài khoản vẫn đã tạo/reset) */
  emailDelivered?: boolean;
}

export interface StaffRoleResponse {
  code: StaffRoleCode;
  name: string;
}

export interface StaffListParams {
  keyword?: string;
  role?: string;
  status?: string;
  page?: number;
  size?: number;
}

export interface StaffCreateRequest {
  fullName: string;
  email: string;
  phone?: string;
  roleCode: StaffRoleCode;
}

export interface StaffUpdateRequest {
  fullName: string;
  phone?: string;
}

/* ---------------------------- /api/user/me ---------------------------- */
export type MyAccountResponse = NguoiDungResponse & { mustChangePassword?: boolean };

export interface UpdateMyProfileRequest {
  fullName: string;
  phone?: string;
}

export interface ChangePasswordRequest {
  currentPassword: string;
  newPassword: string;
}

/** BR-BIZ-01 / BR01-1: 8–64 ký tự, có chữ hoa, chữ thường, chữ số (khớp @StrongPassword). */
export function validateStrongPassword(value: string): string | null {
  if (value.length < 8 || value.length > 64) return 'Mật khẩu phải từ 8–64 ký tự';
  if (!/[A-Z]/.test(value) || !/[a-z]/.test(value) || !/\d/.test(value))
    return 'Mật khẩu phải có chữ hoa, chữ thường và chữ số';
  return null;
}
