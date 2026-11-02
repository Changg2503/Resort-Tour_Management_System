/* ==========================================================================
 * Module 4 — Tour (UC15 Duyệt tour, UC16 Đặt tour). Ánh xạ DTO TourController.
 * ========================================================================== */
import type { BookingStatus } from './booking.interface';
import type { ThanhToanResponse } from './payment.interface';

export type DepartureStatus = 'SCHEDULED' | 'FULL' | 'DEPARTED' | 'COMPLETED' | 'CANCELLED';

/**
 * UC17 (BR17-13): lý do 1 chuyến đã quá hạn điểm danh mà danh sách vẫn chưa đóng.
 * - AUTO_CLOSING: có khách Có mặt, hệ thống đang tự đóng danh sách
 * - NO_BOOKING: chuyến không có khách trong danh sách điểm danh
 * - NOT_CHECKED_IN: còn đơn chưa điểm danh và không có khách Có mặt
 * - ALL_ABSENT: đã điểm danh hết nhưng tất cả khách đều Vắng mặt
 */
export type AttendanceOverdueReason = 'AUTO_CLOSING' | 'NO_BOOKING' | 'NOT_CHECKED_IN' | 'ALL_ABSENT';

export interface LichKhoiHanhResponse {
  id: string;
  tourName?: string | null;
  /** UC17: HDV mở thông tin tour của chuyến được phân công */
  tourId?: string | null;
  tourCode?: string | null;
  departureDate: string;
  departureTime: string | null;
  capacity: number;
  bookedSeats: number;
  availableSlots: number;
  status: DepartureStatus;
  /** BR-LEGAL-17: thông tin HDV được phân công */
  guideName?: string | null;
  guideId?: string | null;
  /** UC17: thời gian khởi hành thực tế — HDV đóng danh sách điểm danh */
  actualDepartureAt?: string | null;
  /** UC17: thời gian hoàn thành thực tế — HDV kết thúc tour */
  actualCompletionAt?: string | null;
  /** UC17 (BR17-12): hạn chót điểm danh = giờ khởi hành + 30 phút (lịch chưa có giờ: 23:59 ngày khởi hành) */
  attendanceDeadline?: string | null;
  /** UC17 (BR17-12): đã quá hạn điểm danh mà danh sách vẫn chưa đóng */
  attendanceOverdue?: boolean | null;
  /** UC17 (BR17-13): lý do cụ thể chuyến quá hạn điểm danh — null khi chuyến không quá hạn */
  attendanceOverdueReason?: AttendanceOverdueReason | null;
  /** UC17: tổng số đơn trong danh sách điểm danh (chỉ có khi chuyến quá hạn) */
  attendanceTotal?: number | null;
  /** UC17: số đơn Có mặt (chỉ có khi chuyến quá hạn) */
  attendancePresent?: number | null;
  /** UC17: số đơn Vắng mặt (chỉ có khi chuyến quá hạn) */
  attendanceAbsent?: number | null;
  /** UC17: số đơn chưa điểm danh (chỉ có khi chuyến quá hạn) */
  attendancePending?: number | null;
}

export interface TourResponse {
  id: string;
  code: string;
  name: string;
  description?: string | null;
  itinerary?: string | null;
  durationHours: number;
  pricePerPerson: number;
  minParticipants: number;
  meetingPoint?: string | null;
  latitude?: number | null;
  longitude?: number | null;
  /** BR-LEGAL-16 */
  safetyWarning: string;
  insuranceInfo: string;
  isActive: boolean;
  images: string[];
  departures: LichKhoiHanhResponse[];
  /** UC18: điểm trung bình đánh giá đã duyệt */
  averageRating?: number | null;
  reviewCount?: number;
  /** Chỉ API admin trả về: số booking PENDING/CONFIRMED */
  activeBookings?: number;
  createdAt?: string;
  updatedAt?: string;
}

export interface TourSearchParams {
  keyword?: string;
  minPrice?: number;
  maxPrice?: number;
  page?: number;
  size?: number;
}

/** UC16: một người tham gia trong booking tour đặt cho nhiều người */
export interface KhachThamGiaTour {
  fullName: string;
  phone?: string | null;
  /** yyyy-MM-dd */
  dateOfBirth?: string | null;
  /** Người đặt tour cũng tham gia */
  isBooker?: boolean;
}

/** UC17: kết quả điểm danh từng người tham gia, null = chưa điểm danh */
export type ParticipantAttendance = 'PRESENT' | 'ABSENT';

export interface KhachThamGiaTourResponse extends KhachThamGiaTour {
  id: string;
  sortOrder: number;
  attendanceStatus?: ParticipantAttendance | null;
}

export interface DatTourRequest {
  lichKhoiHanhId: string;
  numParticipants: number;
  participants: KhachThamGiaTour[];
  contactName: string;
  /** Bắt buộc khi khách tự đặt; lễ tân đặt tại quầy có thể bỏ trống */
  contactEmail?: string;
  contactPhone: string;
  chargeToRoom: boolean;
  datPhongId?: string;
  specialRequests?: string;
}

export interface DatTourResponse {
  id: string;
  bookingCode: string;
  tourId: string;
  tourName: string;
  tourCode: string;
  /** UC16: lịch trình tour gửi cho khách sau khi xác nhận (thay cho vé QR) */
  itinerary?: string | null;
  durationHours?: number | null;
  meetingPoint?: string | null;
  lichKhoiHanhId: string;
  departureDate: string;
  departureTime?: string | null;
  guideName?: string | null;
  /** UC16 (BR-LEGAL-17): liên hệ HDV được phân công — gửi cho khách sau khi xác nhận */
  guidePhone?: string | null;
  guideEmail?: string | null;
  /** UC17: trạng thái chuyến đi — khách chỉ đánh giá khi chuyến đã COMPLETED (BR-BIZ-35) */
  departureStatus?: DepartureStatus | null;
  numParticipants: number;
  /** UC16: danh sách người tham gia (booking cũ có thể rỗng) */
  participants?: KhachThamGiaTourResponse[];
  unitPrice: number;
  totalAmount: number;
  chargeToRoom: boolean;
  datPhongId?: string | null;
  datPhongBookingCode?: string | null;
  /** Tài khoản khách đặt (Admin xem danh sách khách) */
  customerId?: string | null;
  customerName?: string | null;
  customerEmail?: string | null;
  customerPhone?: string | null;
  contactName: string;
  contactEmail?: string | null;
  contactPhone?: string | null;
  roomNumber?: string | null;
  specialRequests?: string | null;
  insuranceInfo?: string | null;
  /** UC17: ghi chú điểm danh của HDV */
  attendanceNote?: string | null;
  status: BookingStatus;
  /** UC18: khách đã đánh giá booking này chưa */
  reviewed?: boolean;
  myReviewId?: string | null;
  myRating?: number | null;
  myComment?: string | null;
  createdAt?: string;
  cancelledAt?: string | null;
  /** Có khi booking online vừa tạo: QR SePay để thanh toán 100% */
  payment?: ThanhToanResponse | null;
}

export interface PhongLuuTruResponse {
  datPhongId: string;
  bookingCode: string;
  roomNumber?: string | null;
}

/* ------------------------- Quản trị tour (UC04) ------------------------- */

export interface TourRequest {
  code: string;
  name: string;
  description?: string;
  itinerary?: string;
  durationHours: number;
  pricePerPerson: number;
  minParticipants: number;
  meetingPoint?: string;
  latitude?: number | null;
  longitude?: number | null;
  safetyWarning: string;
  insuranceInfo: string;
  isActive: boolean;
  images: string[];
}

export interface LichKhoiHanhRequest {
  departureDate: string;
  departureTime?: string | null;
  capacity: number;
  guideId?: string | null;
  status?: DepartureStatus;
}

export interface HuongDanVienResponse {
  id: string;
  fullName: string;
  email: string;
  phone?: string | null;
}

export interface AdminTourBookingParams {
  tourId?: string;
  lichId?: string;
  status?: BookingStatus;
  fromDate?: string;
  toDate?: string;
  keyword?: string;
  page?: number;
  size?: number;
}

/* ------------------------ Đánh giá tour (UC18, UC19) ------------------------ */

export type ReviewStatus = 'PENDING_MODERATION' | 'APPROVED' | 'HIDDEN';

export interface DanhGiaRequest {
  datTourId: string;
  rating: number;
  comment?: string;
}

export interface CapNhatDanhGiaRequest {
  rating: number;
  comment?: string;
}

export interface DanhGiaResponse {
  id: string;
  datTourId: string;
  bookingCode?: string | null;
  tourId?: string | null;
  tourName?: string | null;
  tourCode?: string | null;
  departureDate?: string | null;
  reviewerName: string;
  /** Chỉ API admin trả về */
  reviewerEmail?: string | null;
  rating: number;
  comment?: string | null;
  status: ReviewStatus;
  isVisible: boolean;
  moderatedByName?: string | null;
  moderatedAt?: string | null;
  createdAt: string;
}
