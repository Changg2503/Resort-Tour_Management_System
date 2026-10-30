/**
 * Ghi nhớ đơn đang chờ thanh toán trên trình duyệt để khách (kể cả không có tài khoản) lỡ đóng modal / tab
 * vẫn mở lại đúng QR cũ thay vì tạo đơn mới (đơn cũ vẫn đang giữ phòng / chỗ tour tới khi hết hạn).
 * Dùng localStorage (sống qua việc đóng tab) + hạn giữ chỗ; storage có thể bị chặn nên mọi truy cập đều try/catch.
 */
import { useMemo, useSyncExternalStore } from 'react';
import type { LoaiThanhToan, ThanhToanResponse } from '@/types';

const KEY = 'pendingPayment';
const CHANGE_EVENT = 'pending-payment-change';
const OPEN_EVENT = 'pending-payment-open';

export interface PendingPayment {
  paymentCode: string;
  bookingCode: string;
  loai?: LoaiThanhToan;
  /** ISO — hết hạn giữ chỗ thì coi như không còn */
  expiresAt?: string | null;
}

function isExpired(p: PendingPayment) {
  return !!p.expiresAt && new Date(p.expiresAt).getTime() <= Date.now();
}

export function savePendingPayment(value: PendingPayment) {
  try {
    localStorage.setItem(KEY, JSON.stringify(value));
    window.dispatchEvent(new Event(CHANGE_EVENT));
  } catch {
    // storage bị chặn (private mode) — mã đơn vẫn hiển thị trên màn hình
  }
}

/** Chuỗi thô — dùng làm snapshot ổn định cho useSyncExternalStore. */
export function readPendingPaymentRaw(): string | null {
  try {
    return localStorage.getItem(KEY);
  } catch {
    return null;
  }
}

export function parsePendingPayment(raw: string | null): PendingPayment | null {
  if (!raw) return null;
  try {
    const value = JSON.parse(raw) as PendingPayment;
    return isExpired(value) ? null : value;
  } catch {
    return null;
  }
}

export function readPendingPayment(): PendingPayment | null {
  return parsePendingPayment(readPendingPaymentRaw());
}

export function clearPendingPayment() {
  try {
    localStorage.removeItem(KEY);
    window.dispatchEvent(new Event(CHANGE_EVENT));
  } catch {
    // ignore
  }
}

/** Đăng ký nghe thay đổi (cùng tab qua CHANGE_EVENT, tab khác qua sự kiện storage). */
export function subscribePendingPayment(listener: () => void) {
  const onStorage = (e: StorageEvent) => {
    if (e.key === KEY) listener();
  };
  window.addEventListener(CHANGE_EVENT, listener);
  window.addEventListener('storage', onStorage);
  return () => {
    window.removeEventListener(CHANGE_EVENT, listener);
    window.removeEventListener('storage', onStorage);
  };
}

/**
 * Payment không còn chờ chuyển khoản: hết INITIATED, hoặc đơn cha đã CONFIRMED (lễ tân thu tại quầy) —
 * kiểm tra kép để không phụ thuộc hoàn toàn vào việc backend đã kịp hủy phiên QR.
 */
export function isPaymentSettled(payment: Pick<ThanhToanResponse, 'status' | 'bookingStatus'>) {
  return payment.status !== 'INITIATED' || payment.bookingStatus === 'CONFIRMED';
}

/** Đơn đã được xác nhận đã trả tiền (qua QR hoặc thu tại quầy). */
export function isBookingPaid(payment: Pick<ThanhToanResponse, 'status' | 'bookingStatus'>) {
  return payment.status === 'SUCCEEDED' || payment.bookingStatus === 'CONFIRMED';
}

/** Yêu cầu PendingPaymentBanner mở lại QR của đơn đang chờ (dùng từ modal đặt phòng / tour). */
export function requestOpenPendingPayment() {
  window.dispatchEvent(new Event(OPEN_EVENT));
}

export function subscribeOpenPendingPayment(listener: () => void) {
  window.addEventListener(OPEN_EVENT, listener);
  return () => window.removeEventListener(OPEN_EVENT, listener);
}

/** Đơn đang chờ thanh toán trên trình duyệt này (null nếu không có / đã hết hạn). */
export function usePendingPayment(): PendingPayment | null {
  const raw = useSyncExternalStore(subscribePendingPayment, readPendingPaymentRaw, () => null);
  return useMemo(() => parsePendingPayment(raw), [raw]);
}
