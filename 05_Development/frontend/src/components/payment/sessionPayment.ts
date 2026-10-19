import type { HoaDonPhienBanResponse, SessionPaymentStatus } from '@/types';

export const SESSION_PAYMENT_LABELS: Record<SessionPaymentStatus, string> = {
  UNPAID: 'Chưa thanh toán',
  PENDING_TRANSFER: 'Chờ chuyển khoản',
  PAID: 'Đã thanh toán',
  CHARGED_TO_ROOM: 'Đã ghi nợ phòng',
};

/** Hóa đơn phiên bàn đã tất toán (thu trực tiếp hoặc ghi nợ phòng) — không cho thanh toán lần nữa. */
export function isSessionSettled(invoice: HoaDonPhienBanResponse) {
  return invoice.paymentStatus === 'PAID' || invoice.paymentStatus === 'CHARGED_TO_ROOM';
}
