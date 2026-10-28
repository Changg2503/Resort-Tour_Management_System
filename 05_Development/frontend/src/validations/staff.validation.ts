import type { StaffFormValues } from "@/types";

const EMAIL_PATTERN = /^[^\s@]+@[^\s@]+\.[^\s@]+$/;
const PHONE_PATTERN = /^(0|\+84)\d{9,10}$/;

/**
 * Kiểm tra form tạo / sửa tài khoản nhân viên (khớp StaffCreateRequest / StaffUpdateRequest ở backend).
 * Sửa thì không kiểm email (email là định danh đăng nhập, không đổi được).
 * @return map lỗi theo field; rỗng = hợp lệ
 */
export function validateStaffForm(values: StaffFormValues, editing: boolean): Record<string, string> {
  const errors: Record<string, string> = {};
  const email = values.email.trim().toLowerCase();
  const phone = values.phone.trim();
  if (!values.fullName.trim()) errors.fullName = "Họ tên không được để trống";
  if (!editing) {
    if (!email) errors.email = "Email không được để trống";
    else if (!EMAIL_PATTERN.test(email)) errors.email = "Email không hợp lệ";
  }
  if (phone && !PHONE_PATTERN.test(phone)) errors.phone = "Số điện thoại không hợp lệ";
  return errors;
}
