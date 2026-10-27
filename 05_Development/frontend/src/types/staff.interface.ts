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

/** Vai trò khách hàng — chỉ để lọc / hiển thị, không gán được qua màn quản lý tài khoản. */
export const GUEST_ROLE = 'GUEST' as const;

/** Bộ lọc vai trò ở danh sách tài khoản: rỗng = tất cả, STAFF = mọi nhân viên, GUEST = khách hàng. */
export const ALL_STAFF_FILTER = 'STAFF' as const;

/** BR03-3: MANAGER chỉ tạo/gán các vai trò này. */
export const MANAGER_ASSIGNABLE_ROLES: StaffRoleCode[] = ['RECEPTIONIST', 'FNB_STAFF', 'TOUR_GUIDE'];

export interface StaffResponse {
  id: string;
  email: string;
  fullName: string;
  phone: string | null;
  status: AccountStatus;
  /** GUEST = tài khoản khách hàng (danh sách hiện mọi tài khoản; khách chỉ khóa / mở được) */
  role: StaffRoleCode | typeof GUEST_ROLE | null;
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

/* ------------------------- Màn quản lý tài khoản ------------------------- */

/** Giá trị form tạo / sửa tài khoản nhân viên */
export interface StaffFormValues {
  fullName: string;
  email: string;
  phone: string;
  roleCode: StaffRoleCode;
}

/** Mật khẩu tạm hiển thị sau khi tạo / reset (chỉ dev mode) */
export interface StaffCredential {
  staff: StaffResponse;
  title: string;
}
