/* ==========================================================================
 * Module 4 — Tour (UC15 Duyệt tour, UC16 Đặt tour). Ánh xạ DTO TourController.
 * ========================================================================== */
import type { BookingStatus } from './booking.interface';

export type DepartureStatus = 'SCHEDULED' | 'FULL' | 'DEPARTED' | 'COMPLETED' | 'CANCELLED';

export interface LichKhoiHanhResponse {
  id: string;
  departureDate: string;
  departureTime: string | null;
  capacity: number;
  bookedSeats: number;
  availableSlots: number;
  status: DepartureStatus;
  /** BR-LEGAL-17: thông tin HDV được phân công */
  guideName?: string | null;
  guideId?: string | null;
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
  /** BR-LEGAL-18 */
  refundPolicy: string;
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

export interface DailyForecast {
  date: string;
  description: string;
  icon: string;
  tempMin?: number | null;
  tempMax?: number | null;
  humidity?: number | null;
  windSpeed?: number | null;
  warning?: string | null;
}

export interface WeatherResponse {
  location?: string | null;
  latitude?: number | null;
  longitude?: number | null;
  forecast?: DailyForecast[];
  /** BR15-2: có giá trị khi API thời tiết lỗi/timeout */
  errorMessage?: string | null;
}

export interface DatTourRequest {
  lichKhoiHanhId: string;
  numParticipants: number;
  contactName: string;
  contactPhone: string;
  chargeToRoom: boolean;
  datPhongId?: string;
  refundPolicyAcknowledged: boolean;
  specialRequests?: string;
}

export interface DatTourResponse {
  id: string;
  bookingCode: string;
  tourId: string;
  tourName: string;
  tourCode: string;
  meetingPoint?: string | null;
  lichKhoiHanhId: string;
  departureDate: string;
  departureTime?: string | null;
  guideName?: string | null;
  numParticipants: number;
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
  contactPhone?: string | null;
  roomNumber?: string | null;
  specialRequests?: string | null;
  insuranceInfo?: string | null;
  status: BookingStatus;
  qrTicketCode?: string | null;
  /** BR-BIZ-33: nội dung mã QR vé tour (có chữ ký) */
  qrPayload?: string | null;
  /** UC18: khách đã đánh giá booking này chưa */
  reviewed?: boolean;
  myRating?: number | null;
  createdAt?: string;
  cancelledAt?: string | null;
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
  refundPolicy: string;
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
