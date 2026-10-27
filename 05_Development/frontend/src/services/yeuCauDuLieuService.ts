import { request } from './http';
import type {
  BaseResponsePaging,
  YeuCauDuLieuListParams,
  YeuCauDuLieuResponse,
  YeuCauXoaRequest,
} from '@/types';

/* =========================================================================
 * YeuCauDuLieuController — /api/yeu-cau-du-lieu  (UC05 — NĐ 356/2025)
 *   POST /gui-yeu-cau-xoa                {password, reason?} -> 201 (khách)
 *   GET  /me                             lịch sử yêu cầu của tôi
 *   GET  /admin/all?status=&page=&size=  ADMIN, MANAGER (phân trang)
 *   POST /admin/{id}/duyet               ADMIN — duyệt + thực thi ẩn danh hóa
 *   POST /admin/{id}/tu-choi             ADMIN — {reason}
 * ======================================================================= */
export const yeuCauDuLieuService = {
  guiYeuCauXoa(payload: YeuCauXoaRequest) {
    return request<YeuCauDuLieuResponse>({ url: '/yeu-cau-du-lieu/gui-yeu-cau-xoa', method: 'POST', data: payload });
  },

  cuaToi() {
    return request<YeuCauDuLieuResponse[]>({ url: '/yeu-cau-du-lieu/me', method: 'GET' });
  },

  layTatCaYeuCauAdmin(params: YeuCauDuLieuListParams) {
    return request<BaseResponsePaging<YeuCauDuLieuResponse>>({
      url: '/yeu-cau-du-lieu/admin/all',
      method: 'GET',
      params: { ...params, status: params.status || undefined },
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
