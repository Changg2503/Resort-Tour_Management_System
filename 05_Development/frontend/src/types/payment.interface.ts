/* ==========================================================================
 * Thanh toán SePay (VietQR) — trả trước 100% khi đặt phòng / đặt tour.
 * Dự án KHÔNG nhận cọc và KHÔNG hỗ trợ hủy / hoàn tiền.
 * ========================================================================== */

export type LoaiThanhToan = 'DAT_PHONG' | 'DAT_TOUR';

/**
 * INITIATED = chờ chuyển khoản, SUCCEEDED = đã nhận đủ, FAILED = quá hạn giữ chỗ,
 * CANCELLED = QR bị hủy vì đơn đã thu tiền tại quầy (PAY-07)
 */
export type PaymentStatus = 'INITIATED' | 'SUCCEEDED' | 'FAILED' | 'REFUNDED' | 'CANCELLED';

export type PaymentMethod = 'CASH' | 'CARD' | 'VNPAY' | 'STRIPE' | 'BANK_TRANSFER';

export interface ThanhToanResponse {
  /** Cũng là nội dung chuyển khoản bắt buộc */
  paymentCode: string;
  scope: string;
  status: PaymentStatus;
  amount: number;
  bookingCode: string | null;
  /** Trạng thái đơn phòng / tour liên kết (PENDING, CONFIRMED, CANCELLED...) — căn cứ thứ 2 để đóng popup QR */
  bookingStatus?: string | null;
  bankCode: string;
  accountNumber: string;
  accountHolder: string;
  qrUrl: string;
  expiresAt: string | null;
  paidAt?: string | null;
  /** Demo: QR chỉ thu số tiền thử nghiệm (SEPAY_TEST_AMOUNT) nhưng đơn vẫn tính là trả đủ 100% */
  testMode?: boolean;
}

export interface TraCuuDonRequest {
  bookingCode: string;
  email: string;
}

export interface TraCuuDonResponse {
  loaiDon: 'PHONG' | 'TOUR';
  bookingCode: string;
  status: string;
  tenDichVu: string | null;
  ngayBatDau: string | null;
  ngayKetThuc?: string | null;
  gioKhoiHanh?: string | null;
  soKhach: number;
  tongTien: number;
  daThanhToan: number;
  contactNameMasked: string | null;
  contactPhoneMasked: string | null;
  /** Còn khi đơn đang chờ thanh toán */
  paymentCode?: string | null;
}
