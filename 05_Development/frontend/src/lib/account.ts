import type { StaffResponse } from '@/types';
import { GUEST_ROLE } from '@/types/staff.interface';

/* ==========================================================================
 * Helper cho màn quản lý tài khoản (UC03)
 * ========================================================================== */

/** Khóa tạm (5 lần đăng nhập sai — BR-BIZ-02) còn hiệu lực? */
export function isTempLocked(account: StaffResponse): boolean {
  return !!account.lockedUntil && new Date(account.lockedUntil).getTime() > Date.now();
}

/** Tài khoản khách hàng: chỉ khóa / mở, không sửa / đổi vai trò / reset mật khẩu. */
export function isGuestAccount(account: StaffResponse): boolean {
  return account.role === GUEST_ROLE;
}

/** Thao tác khóa / mở tiếp theo của tài khoản: Vô hiệu hóa (đang hoạt động) / Kích hoạt / Mở khóa. */
export function nextStatusAction(account: StaffResponse): { disabling: boolean; label: string } {
  const disabling = account.status === 'ACTIVE' && !isTempLocked(account);
  if (disabling) return { disabling, label: 'Vô hiệu hóa' };
  return { disabling, label: account.status === 'DISABLED' ? 'Kích hoạt' : 'Mở khóa' };
}
