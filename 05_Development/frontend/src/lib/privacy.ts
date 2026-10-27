import { ERASURE_SLA_HOURS } from '@/constants/privacy.constant';
import type { HangChoXoaThongKe, PurgeQueueFilterKey, YeuCauDuLieuResponse } from '@/types';

/* ==========================================================================
 * Helper cho màn xóa dữ liệu cá nhân (UC05 + hàng chờ xóa theo đơn)
 * ========================================================================== */

/** UC05 — hạn phải xử lý: RECEIVED -> gửi + 72h (EF05-B); PROCESSING -> dueAt (BR-LEGAL-03); còn lại null. */
export function erasureDeadline(request: YeuCauDuLieuResponse): string | null {
  if (request.status === 'RECEIVED') {
    const requestedAt = new Date(request.requestedAt);
    if (Number.isNaN(requestedAt.getTime())) return null;
    return new Date(requestedAt.getTime() + ERASURE_SLA_HOURS * 3600_000).toISOString();
  }
  if (request.status === 'PROCESSING') return request.dueAt ?? null;
  return null;
}

/** UC05 — yêu cầu đã quá hạn xét duyệt / thực thi chưa. */
export function isErasurePastDue(request: YeuCauDuLieuResponse): boolean {
  if (request.overdue) return true;
  return request.status === 'PROCESSING' && !!request.dueAt && new Date(request.dueAt).getTime() < Date.now();
}

/** Hàng chờ — kèm số lượng cạnh lựa chọn cần xử lý, vd "Khách yêu cầu xóa ngay (2)". */
export function purgeFilterLabel(key: PurgeQueueFilterKey, label: string, stats: HangChoXoaThongKe | null): string {
  const count = key === 'REQUESTED' ? stats?.purgeRequested : key === 'DUE_SOON' ? stats?.dueWithin24h : 0;
  return count ? `${label} (${count})` : label;
}
