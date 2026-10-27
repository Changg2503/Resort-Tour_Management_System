import type { MyProfileFormValues } from "@/types";

const PHONE_PATTERN = /^(0|\+84)\d{9,10}$/;

/** Kiểm tra form "Thông tin cá nhân" (khớp UpdateMyProfileRequest). @return map lỗi theo field; rỗng = hợp lệ */
export function validateMyProfile(values: MyProfileFormValues): Record<string, string> {
  const errors: Record<string, string> = {};
  const fullName = values.fullName.trim();
  const phone = values.phone.trim();
  if (!fullName) errors.fullName = "Họ tên không được để trống";
  else if (fullName.length > 150) errors.fullName = "Họ tên tối đa 150 ký tự";
  if (phone && !PHONE_PATTERN.test(phone)) errors.phone = "Số điện thoại không hợp lệ";
  return errors;
}
