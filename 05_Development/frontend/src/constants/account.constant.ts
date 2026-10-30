import type { BadgeTone } from "@/components/common/Badge";
import type { AccountStatus, StaffRoleCode, StatusLabel } from "@/types";
import { GUEST_ROLE } from "@/types/staff.interface";

/* ==========================================================================
 * Màn quản lý tài khoản (UC03) — nhân viên + khách hàng
 * ========================================================================== */

export const ACCOUNT_STATUS_LABEL: Record<AccountStatus, StatusLabel> = {
  ACTIVE: { text: "Hoạt động", tone: "green" },
  LOCKED: { text: "Bị khóa", tone: "red" },
  DISABLED: { text: "Vô hiệu hóa", tone: "slate" },
  PENDING_VERIFICATION: { text: "Chờ xác thực", tone: "amber" },
  ANONYMIZED: { text: "Đã ẩn danh", tone: "slate" },
};

export const ACCOUNT_ROLE_TONE: Record<StaffRoleCode | typeof GUEST_ROLE, BadgeTone> = {
  RECEPTIONIST: "blue",
  FNB_STAFF: "amber",
  TOUR_GUIDE: "green",
  MANAGER: "gold",
  ADMIN: "red",
  GUEST: "slate",
};

/** Trạng thái có trong bộ lọc — "Đã ẩn danh" để xem tài khoản khách đã xóa (UC05) */
export const ACCOUNT_STATUS_FILTER_OPTIONS: AccountStatus[] = [
  "ACTIVE",
  "LOCKED",
  "DISABLED",
  "PENDING_VERIFICATION",
  "ANONYMIZED",
];
