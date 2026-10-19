import type { DepartureStatus } from './tour.interface';

/* ==========================================================================
 * TongQuanController — GET /api/tong-quan
 * Mỗi khối chỉ có khi vai trò được xem (backend bỏ khối null khỏi JSON).
 * ========================================================================== */

export interface PhongTongQuan {
  tongPhong: number;
  /** Phòng đang hoạt động (IN_SERVICE) — mẫu số của tỷ lệ lấp đầy. */
  dangHoatDong: number;
  dangCoKhach: number;
  phongTrong: number;
  chuaDon: number;
  ngungHoatDong: number;
  /** % — đã làm tròn 1 chữ số thập phân. */
  tyLeLapDay: number;
}

export interface LuotLuuTru {
  datPhongId: string;
  bookingCode: string;
  contactName: string;
  contactPhone?: string | null;
  checkInDate: string;
  checkOutDate: string;
  soKhach: number;
  soPhong: string[];
  hangPhong: string[];
  /** Đã quá ngày trả phòng nhưng chưa check-out. */
  quaHan: boolean;
}

export interface LeTanTongQuan {
  khachDen: LuotLuuTru[];
  khachDi: LuotLuuTru[];
  dangLuuTru: LuotLuuTru[];
  donChoThanhToan: number;
}

/** Tiền đã thu trong ngày theo phạm vi thanh toán. */
export interface DoanhThuNgay {
  ngay: string;
  datPhong: number;
  hoaDonTraPhong: number;
  tour: number;
  nhaHang: number;
  tong: number;
}

export interface DoanhThuTongQuan {
  homNay: DoanhThuNgay;
  /** 7 ngày gần nhất, cũ -> mới. */
  bayNgay: DoanhThuNgay[];
  tongBayNgay: number;
}

export interface ChuyenTour {
  lichKhoiHanhId: string;
  tourCode: string;
  tourName: string;
  departureTime?: string | null;
  bookedSeats: number;
  capacity: number;
  guideName?: string | null;
  status: DepartureStatus;
}

export interface TourTongQuan {
  chuyenHomNay: ChuyenTour[];
  bookingChoThanhToan?: number | null;
  chiChuyenCuaToi: boolean;
}

export interface NhaHangTongQuan {
  donChoXuLy: number;
  donDangLam: number;
  datBanHomNay: number;
  datBanChoXacNhan: number;
  banDangPhucVu: number;
}

export interface TongQuanResponse {
  ngay: string;
  capNhatLuc: string;
  phong?: PhongTongQuan;
  leTan?: LeTanTongQuan;
  doanhThu?: DoanhThuTongQuan;
  tour?: TourTongQuan;
  nhaHang?: NhaHangTongQuan;
}
