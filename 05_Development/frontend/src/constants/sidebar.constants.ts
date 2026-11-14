import {
  BedDouble,
  Compass,
  LayoutDashboard,
  ShieldCheck,
  UtensilsCrossed,
} from "lucide-react";
import PATH from "@/configs/path";
import type { SidebarItem } from "@/types";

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
        to: PATH.ADMIN_RESIDENCE_DECLARATION,
        label: "Khai báo lưu trú",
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
        roles: ["MANAGER", "ADMIN", "RECEPTIONIST"],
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
        label: "Điều phối Bếp",
        roles: ["FNB_STAFF", "MANAGER", "ADMIN"],
      },
      {
        to: PATH.ADMIN_TABLE_RESERVATIONS,
        label: "Quản lý Đặt bàn",
        roles: ["FNB_STAFF", "MANAGER", "ADMIN"],
      },
      {
        to: PATH.ADMIN_RESTAURANT_BILLING,
        label: "Thanh toán Nhà hàng",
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
        // Tab hàng chờ: lễ tân trở lên (xóa ngay chỉ ADMIN). Tab yêu cầu UC05: MANAGER xem, chỉ ADMIN duyệt/từ chối
        roles: ["RECEPTIONIST", "MANAGER", "ADMIN"],
      },
    ],
  },
];
