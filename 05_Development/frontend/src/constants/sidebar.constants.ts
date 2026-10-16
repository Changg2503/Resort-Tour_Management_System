import type { LucideIcon } from "lucide-react";
import {
  BedDouble,
  Compass,
  LayoutDashboard,
  ShieldCheck,
  UtensilsCrossed,
} from "lucide-react";
import PATH from "@/configs/path";
import type { RoleCode } from "@/types";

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

/** Danh sách menu duy nhất của Sidebar Admin. */
export const ADMIN_SIDE_BAR: SidebarItem[] = [
  {
    key: "dashboard",
    label: "Tổng quan",
    icon: LayoutDashboard,
    to: PATH.ADMIN,
    end: true,
    roles: ["RECEPTIONIST", "MANAGER", "ADMIN"],
  },
  {
    key: "room",
    label: "Phòng",
    icon: BedDouble,
    items: [
      {
        to: PATH.ADMIN_RESERVATIONS,
        label: "Đặt phòng & Check-in",
        roles: ["RECEPTIONIST", "MANAGER", "ADMIN"],
      },
      {
        to: PATH.ADMIN_FOLIO,
        label: "Quản lý Sổ Folio",
        roles: ["RECEPTIONIST", "MANAGER", "ADMIN"],
      },
      {
        to: PATH.ADMIN_ROOM_TYPES,
        label: "Hạng phòng",
        roles: ["MANAGER", "ADMIN"],
      },
      {
        to: PATH.ADMIN_ROOMS,
        label: "Phòng vật lý",
        roles: ["RECEPTIONIST", "MANAGER", "ADMIN"],
      },
    ],
  },
  {
    key: "restaurant",
    label: "Nhà hàng",
    icon: UtensilsCrossed,
    items: [
      {
        to: PATH.ADMIN_KITCHEN,
        label: "Bếp & Nhà hàng",
        roles: ["FNB_STAFF", "MANAGER", "ADMIN"],
      },
      {
        to: PATH.ADMIN_TABLE_RESERVATIONS,
        label: "Quản lý Đặt bàn",
        roles: ["FNB_STAFF", "MANAGER", "ADMIN"],
      },
      {
        to: PATH.ADMIN_RESTAURANT_BILLING,
        label: "Thanh toán F&B",
        roles: ["FNB_STAFF", "MANAGER", "ADMIN"],
      },
      {
        to: PATH.ADMIN_RESTAURANT,
        label: "Quản lý nhà hàng",
        roles: ["MANAGER", "ADMIN"],
      },
    ],
  },
  {
    key: "tour",
    label: "Tour du lịch",
    icon: Compass,
    items: [
      {
        to: PATH.ADMIN_TOURS,
        label: "Quản lý Tour",
        roles: ["MANAGER", "ADMIN", "TOUR_GUIDE", "RECEPTIONIST"],
      },
      {
        to: PATH.ADMIN_TOUR_BOOKINGS,
        label: "Khách đặt Tour",
        roles: ["MANAGER", "ADMIN", "TOUR_GUIDE", "RECEPTIONIST"],
      },
      {
        to: PATH.ADMIN_TOUR_REVIEWS,
        label: "Đánh giá Tour",
        roles: ["MANAGER", "ADMIN", "TOUR_GUIDE", "RECEPTIONIST"],
      },
    ],
  },
  {
    key: "system",
    label: "Hệ thống",
    icon: ShieldCheck,
    items: [
      // UC03: MANAGER quản lý nhân viên cấp dưới (RECEPTIONIST, FNB_STAFF, TOUR_GUIDE)
      {
        to: PATH.ADMIN_ACCOUNTS,
        label: "Tài khoản",
        roles: ["ADMIN", "MANAGER"],
      },
      {
        to: PATH.ADMIN_DATA_REQUESTS,
        label: "Xóa Dữ liệu (NĐ 356)",
        roles: ["ADMIN", "MANAGER"], // UC05: MANAGER xem danh sách, chỉ ADMIN duyệt/từ chối
      },
    ],
  },
];
