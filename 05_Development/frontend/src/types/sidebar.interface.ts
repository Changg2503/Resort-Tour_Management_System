/* ==========================================================================
 * Kiểu dữ liệu cho sidebar trang quản trị (AdminLayout)
 * ========================================================================== */

import type { LucideIcon } from "lucide-react";
import type { RoleCode } from "./common.interface";

export interface SidebarItem {
  to: string;
  label: string;
  end?: boolean; // true khi không có path con
  roles?: RoleCode[]; // không khai báo roles thì tất cả nhân viên đều có thể xem.
}

/** Mục đứng riêng ở đầu sidebar, có icon. */
export interface SidebarTopItem extends SidebarItem {
  icon: LucideIcon;
}

/** Nhóm menu trên sidebar admin (Phòng / Nhà hàng / Tour du lịch / Hệ thống). */
export interface SidebarGroup {
  key: string;
  label: string;
  icon: LucideIcon;
  items: SidebarItem[];
}
