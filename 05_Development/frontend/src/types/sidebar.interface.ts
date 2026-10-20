/* ==========================================================================
 * Kiểu dữ liệu cho sidebar trang quản trị (AdminLayout)
 * ========================================================================== */

import type { LucideIcon } from "lucide-react";
import type { RoleCode } from "./common.interface";

/** Mục menu trên sidebar admin (có thể là menu đơn hoặc nhóm chứa submenu). */
export interface SidebarItem {
  key: string;
  label: string;
  icon: LucideIcon;
  to?: string; // Dành cho menu đơn trực tiếp (như Tổng quan)
  end?: boolean;
  roles?: RoleCode[]; // Danh sách role được phép xem mục này
  items?: SidebarSubItem[]; // Danh sách menu con nếu là nhóm
}

/** Mục con trong một nhóm menu (submenu). */
export interface SidebarSubItem {
  to: string;
  label: string;
  roles?: RoleCode[]; // không khai báo thì tất cả nhân viên có quyền vào nhóm đều xem được
}
