import { IdCard, KeyRound, ShieldCheck, UserRound } from "lucide-react";
import type { ProfileTabDef } from "@/types";

/** Các tab của trang "Tài khoản của tôi" (thứ tự hiển thị trên menu) */
export const PROFILE_TABS: ProfileTabDef[] = [
  { key: "thong-tin", label: "Thông tin cá nhân", desc: "Họ tên, số điện thoại", icon: UserRound },
  { key: "bao-mat", label: "Mật khẩu & bảo mật", desc: "Đổi mật khẩu đăng nhập", icon: KeyRound },
  { key: "dinh-danh", label: "Giấy tờ định danh", desc: "CCCD / Hộ chiếu", icon: IdCard },
  {
    key: "quyen-rieng-tu",
    label: "Quyền riêng tư",
    desc: "Thời hạn lưu trữ, xóa dữ liệu",
    icon: ShieldCheck,
    guestOnly: true,
  },
];
