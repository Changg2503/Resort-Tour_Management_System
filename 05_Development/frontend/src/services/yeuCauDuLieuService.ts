import { request } from './http';

/* =========================================================================
 * YeuCauDuLieuController — /api/yeu-cau-du-lieu  (UC05 — NĐ 356/2025)
 *   POST /gui-yeu-cau-xoa        {password, reason?} -> 201 (khách)
 *   GET  /me                     lịch sử yêu cầu của tôi
 *   GET  /admin/all?status=      ADMIN, MANAGER
 *   POST /admin/{id}/duyet       ADMIN — duyệt + thực thi ẩn danh hóa
 *   POST /admin/{id}/tu-choi     ADMIN — {reason}
 * ======================================================================= */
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
  /** RECEIVED quá 72h */
  overdue: boolean;
}

export interface YeuCauXoaRequest {
  password: string;
  reason?: string;
}

/** Hạn xử lý theo NĐ 356/2025 (giờ). */
export const ERASURE_SLA_HOURS = 72;

export const yeuCauDuLieuService = {
  guiYeuCauXoa(payload: YeuCauXoaRequest) {
    return request<YeuCauDuLieuResponse>({ url: '/yeu-cau-du-lieu/gui-yeu-cau-xoa', method: 'POST', data: payload });
  },

  cuaToi() {
    return request<YeuCauDuLieuResponse[]>({ url: '/yeu-cau-du-lieu/me', method: 'GET' });
  },

  layTatCaYeuCauAdmin(status?: DataRequestStatus | '') {
    return request<YeuCauDuLieuResponse[]>({
      url: '/yeu-cau-du-lieu/admin/all',
      method: 'GET',
      params: status ? { status } : undefined,
    });
  },

  duyetYeuCau(id: string) {
    return request<YeuCauDuLieuResponse>({ url: `/yeu-cau-du-lieu/admin/${id}/duyet`, method: 'POST' });
  },

  tuChoiYeuCau(id: string, reason: string) {
    return request<YeuCauDuLieuResponse>({
      url: `/yeu-cau-du-lieu/admin/${id}/tu-choi`,
      method: 'POST',
      data: { reason },
    });
  },
};

export default yeuCauDuLieuService;
