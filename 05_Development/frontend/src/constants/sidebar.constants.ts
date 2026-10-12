import PATH from "@/configs/path";
import type { RoleCode } from "@/types";

export interface SidebarItem {
  to: string;
  label: string;
  end?: boolean; // true khi no path con
  roles?: RoleCode[]; //  không khai báo roles thì tất cả nhân viên đều có thể xem.
}

export const ADMIN_SIDE_BAR: SidebarItem[] = [
  { to: PATH.ADMIN, end: true, label: "Tổng quan" },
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
    to: PATH.ADMIN_DATA_REQUESTS,
    label: "Yêu cầu Xóa Dữ liệu (NĐ 356)",
    roles: ["ADMIN", "MANAGER"], // UC05: MANAGER xem danh sách, chỉ ADMIN duyệt/từ chối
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
    label: "Qu\u1ea3n l\u00fd nh\u00e0 h\u00e0ng",
    roles: ["MANAGER", "ADMIN"],
  },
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
  // UC03: MANAGER quản lý nhân viên cấp dưới (RECEPTIONIST, FNB_STAFF, TOUR_GUIDE)
  { to: PATH.ADMIN_ACCOUNTS, label: "Tài khoản", roles: ["ADMIN", "MANAGER"] },
];
