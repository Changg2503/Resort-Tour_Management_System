import type { BadgeTone } from '@/components/common/Badge';

/* ==========================================================================
 * Quyền riêng tư — xóa dữ liệu cá nhân (NĐ 356/2025)
 *   - UC05 yêu cầu xóa tài khoản: YeuCauDuLieuController (/api/yeu-cau-du-lieu)
 *   - Hàng chờ tự động xóa theo đơn: AdminPrivacyController (/api/admin/hang-cho-xoa)
 * Ánh xạ 1-1 với DTO backend: YeuCauDuLieuResponse, HangChoXoaResponse, HangChoXoaThongKeResponse.
 * ========================================================================== */

// ----------------------------- UC05 — xóa tài khoản -----------------------------

export type DataRequestStatus = 'RECEIVED' | 'PROCESSING' | 'COMPLETED' | 'REJECTED';

export interface YeuCauDuLieuResponse {
  id: string;
  nguoiDungId: string;
  nguoiDungEmail: string;
  nguoiDungHoTen: string;
  requestType: 'ERASURE' | 'ACCESS' | 'RECTIFICATION' | string;
  status: DataRequestStatus;
  reason?: string | null;
  requestedAt: string;
  approvedAt?: string | null;
  /** BR-LEGAL-03: hạn thực thi (duyệt + 72h) */
  dueAt?: string | null;
  /** EF05-B: thời điểm hệ thống cảnh báo quá 72h chưa duyệt */
  escalatedAt?: string | null;
  rejectReason?: string | null;
  processedAt?: string | null;
  processedByEmail?: string | null;
  /** Họ tên Admin đã duyệt / từ chối */
  processedByName?: string | null;
  /** RECEIVED quá 72h */
  overdue: boolean;
}

export interface YeuCauXoaRequest {
  password: string;
  reason?: string;
}

export interface YeuCauDuLieuListParams {
  status?: DataRequestStatus | '';
  page: number;
  size: number;
}

// ----------------------------- Hàng chờ xóa theo đơn -----------------------------

/** SCHEDULED = đang đếm ngược, ON_HOLD = tạm hoãn, PURGED = đã xóa */
export type PurgeQueueStatus = 'SCHEDULED' | 'ON_HOLD' | 'PURGED';
export type PurgeTargetType = 'DAT_PHONG' | 'DAT_TOUR' | 'DAT_BAN';

export interface HangChoXoaResponse {
  id: string;
  targetType: PurgeTargetType;
  targetId: string;
  /** null nếu đơn không còn trong hệ thống */
  bookingCode: string | null;
  /** Trạng thái đơn lúc vào hàng chờ */
  triggerStatus: string;
  enqueuedAt: string;
  dueAt: string;
  status: PurgeQueueStatus;
  holdReason?: string | null;
  heldByName?: string | null;
  heldAt?: string | null;
  purgedAt?: string | null;
  /** null = job tự động */
  purgedByName?: string | null;
  /** Lễ tân đánh dấu khách yêu cầu xóa ngay (chờ ADMIN) */
  purgeRequestedAt?: string | null;
  purgeRequestedByName?: string | null;
  /** Cách đã xác minh khách */
  purgeRequestNote?: string | null;
  attempts: number;
  lastError?: string | null;
}

export interface HangChoXoaThongKe {
  scheduled: number;
  dueWithin24h: number;
  /** Đang chờ ADMIN xóa ngay theo yêu cầu khách */
  purgeRequested: number;
  onHold: number;
  purged: number;
  purgeAfterHours: number;
}

export interface HangChoXoaListParams {
  status?: PurgeQueueStatus | '';
  q?: string;
  /** Chỉ đơn khách yêu cầu xóa ngay */
  requested?: boolean;
  /** Chỉ đơn có hạn xóa trong 24 giờ tới */
  dueSoon?: boolean;
  page: number;
  size: number;
}

/**
 * Lựa chọn ở bộ lọc màn hàng chờ: trạng thái thật, hoặc
 * REQUESTED = đang đếm ngược + khách yêu cầu xóa ngay; DUE_SOON = đang đếm ngược + hạn trong 24 giờ.
 */
export type PurgeQueueFilterKey = PurgeQueueStatus | '' | 'REQUESTED' | 'DUE_SOON';

/** Modal nhập lý do: tạm hoãn, hoặc lễ tân chuyển yêu cầu xóa ngay cho ADMIN */
export type PurgeReasonMode = 'hold' | 'request';

/** Đơn đang mở modal nhập lý do ở màn hàng chờ */
export interface PurgeReasonTarget {
  entry: HangChoXoaResponse;
  mode: PurgeReasonMode;
}

// ----------------------------- Hiển thị -----------------------------

/** Tab của trang "Xóa dữ liệu cá nhân" (giá trị ?tab= trên URL) */
export type PrivacyPageTab = 'theo-don' | 'tai-khoan';

/** Nhãn + màu Badge của một trạng thái */
export interface StatusLabel {
  text: string;
  tone: BadgeTone;
}

/** Nội dung của modal nhập lý do (ReasonModal) */
export interface ReasonModalCopy {
  title: string;
  intro: string;
  label: string;
  placeholder?: string;
  /** Thông báo lỗi khi để trống */
  empty: string;
  submit: string;
}
