/* ==========================================================================
 * Kiểu dữ liệu ánh xạ 1-1 với DTO / enum của backend (Đặt phòng & Check-in)
 * ========================================================================== */

import type { ThanhToanResponse } from "./payment.interface";

export type BookingStatus =
  | "PENDING"
  | "CONFIRMED"
  | "CHECKED_IN"
  | "CHECKED_OUT"
  | "COMPLETED"
  | "CANCELLED"
  | "NO_SHOW";

export interface DatPhongCreateRequest {
  hangPhongId: string;
  hangPhongIds?: string[];
  contactName: string;
  contactEmail?: string;
  contactPhone?: string;
  /** Không bắt buộc khi đặt online — lễ tân sẽ xác minh & bổ sung khi check-in */
  idNumber?: string;
  idType?: "CCCD" | "PASSPORT";
  checkInDate: string;
  checkOutDate: string;
  numAdults: number;
  numChildren: number;
  specialRequest?: string;
  consentAccepted: boolean;
}

export interface GuestDeclarationDto {
  fullName: string;
  dateOfBirth: string;
  gender: "MALE" | "FEMALE" | "OTHER";
  idType?: "CCCD" | "PASSPORT" | "OTHER";
  idNumber: string;
  nationality?: string;
  /** Bắt buộc với khách Việt Nam (Luật Cư trú Đ.30) */
  permanentAddress?: string;
  /** Lý do lưu trú; bỏ trống = "Du lịch, nghỉ dưỡng" */
  stayPurpose?: string;
  /** Phòng khách ở — bắt buộc khi đơn có nhiều phòng */
  phongId?: string;
  isPrimaryGuest?: boolean;
}

export interface ChiTietPhongGanDto {
  chiTietDatPhongId: string;
  phongId: string;
}

export interface CheckInRequest {
  chiTietDatPhongId?: string;
  phongId?: string;
  danhSachPhongGan?: ChiTietPhongGanDto[];
  /** CCCD/Hộ chiếu của người đặt phòng — chỉ cần gửi khi đơn online chưa có sẵn số này */
  contactIdNumber?: string;
  /** Loại giấy tờ của người đặt — backend kiểm tra định dạng contactIdNumber */
  contactIdType?: "CCCD" | "PASSPORT" | "OTHER";
  /** Lễ tân đã xác nhận đổi sang số mới khi số nhập lúc check-in khác số đã lưu khi đặt phòng */
  xacNhanDoiCccd?: boolean;
  danhSachKhach: GuestDeclarationDto[];
}

/** POST /dat-phong/admin/{id}/kiem-tra-cccd — chỉ trả số đã che */
export interface KiemTraCccdResponse {
  daCoSoGiayTo: boolean;
  khop: boolean;
  soDaLuuMasked?: string | null;
  soMoiMasked?: string | null;
  thongBao?: string | null;
}

export interface ChiTietDatPhongResponse {
  id: string;
  hangPhongId: string | null;
  hangPhongName: string | null;
  phongId: string | null;
  roomNumber: string | null;
  ratePerNight?: number;
}

export interface DatPhongResponse {
  id: string;
  bookingCode: string;
  contactName: string;
  contactEmail: string | null;
  contactPhone: string | null;
  idNumberMasked: string | null;
  checkInDate: string;
  checkOutDate: string;
  numAdults: number;
  numChildren: number;
  status: BookingStatus;
  /** Số tiền đã trả trước (0 = chờ thanh toán, = estimatedTotal khi đã trả đủ 100%) */
  depositAmount: number;
  estimatedTotal: number;
  specialRequest: string | null;
  createdAt: string;
  hangPhongId: string | null;
  hangPhongName: string | null;
  chiTietDatPhongId: string | null;
  phongId: string | null;
  roomNumber: string | null;
  /** Có khi đơn online vừa tạo: QR SePay để thanh toán 100% */
  payment?: ThanhToanResponse | null;
  details?: ChiTietDatPhongResponse[];
}

export interface SelectedRoomItem {
  cartItemId: string;
  hangPhongId: string;
  hangPhongName: string;
  basePrice: number;
  vatRate?: number;
  numAdults: number;
  numChildren: number;
  assignedRoomId?: string;
  assignedRoomNumber?: string;
}

export interface AccompanyingGuestItem {
  id: string;
  fullName: string;
  idNumber: string;
  dateOfBirth: string;
  /** '' = chưa chọn (không điền giá trị giả) */
  gender: "MALE" | "FEMALE" | "OTHER" | "";
  nationality: string;
}

export interface UpsellPackage {
  id: string;
  name: string;
  price: number;
  iconName: string;
  desc: string;
}
