import axios from 'axios';
import { http, request, ApiError, toApiError } from './http';
import type {
  KhaiBaoLuuTruFilter,
  KhaiBaoLuuTruNhomResponse,
  KhaiBaoLuuTruRequest,
  KhaiBaoLuuTruResponse,
  KhaiBaoLuuTruTongHopResponse,
} from '../types';

/* =========================================================================
 * KhaiBaoLuuTruController — /api/khai-bao-luu-tru (RECEPTIONIST | MANAGER | ADMIN)
 *   GET    /                         ?ngay&trangThai&keyword -> danh sách gom theo đơn
 *   GET    /tong-hop                 ?ngay                   -> số liệu đã / chưa / quá hạn
 *   GET    /dat-phong/{datPhongId}                           -> khai báo của 1 đơn (kèm phòng đã gán)
 *   POST   /                                                 -> thêm khách đến sau
 *   PUT    /{id}                                             -> sửa (bản đã gửi -> chuyển về chưa khai báo)
 *   DELETE /{id}                                             -> xóa khách khai nhầm
 *   POST   /danh-dau-da-khai-bao     { ids }                 -> xác nhận đã gửi công an
 *   GET    /xuat-file                ?ngay&trangThai          -> file .xlsx
 * ======================================================================= */

function cleanParams(filter: KhaiBaoLuuTruFilter) {
  const params: Record<string, string> = {};
  if (filter.ngay) params.ngay = filter.ngay;
  if (filter.trangThai) params.trangThai = filter.trangThai;
  if (filter.keyword?.trim()) params.keyword = filter.keyword.trim();
  return params;
}

/** Lỗi của request responseType=blob: body lỗi JSON bị bọc trong Blob -> đọc lại để lấy msg. */
async function toBlobApiError(err: unknown): Promise<ApiError> {
  if (axios.isAxiosError(err) && err.response?.data instanceof Blob) {
    const status = err.response.status;
    try {
      const body = JSON.parse(await err.response.data.text()) as { msg?: string; message?: string };
      return new ApiError(body.msg ?? body.message ?? 'Có lỗi xảy ra', status);
    } catch {
      return new ApiError('Không xuất được file', status);
    }
  }
  return toApiError(err);
}

export const khaiBaoLuuTruService = {
  layDanhSach(filter: KhaiBaoLuuTruFilter) {
    return request<KhaiBaoLuuTruNhomResponse[]>({ url: '/khai-bao-luu-tru', method: 'GET', params: cleanParams(filter) });
  },

  layTongHop(ngay?: string) {
    return request<KhaiBaoLuuTruTongHopResponse>({
      url: '/khai-bao-luu-tru/tong-hop',
      method: 'GET',
      params: ngay ? { ngay } : undefined,
    });
  },

  layTheoDatPhong(datPhongId: string) {
    return request<KhaiBaoLuuTruNhomResponse>({ url: `/khai-bao-luu-tru/dat-phong/${datPhongId}`, method: 'GET' });
  },

  themKhach(payload: KhaiBaoLuuTruRequest) {
    return request<KhaiBaoLuuTruResponse>({ url: '/khai-bao-luu-tru', method: 'POST', data: payload });
  },

  capNhat(id: string, payload: KhaiBaoLuuTruRequest) {
    return request<KhaiBaoLuuTruResponse>({ url: `/khai-bao-luu-tru/${id}`, method: 'PUT', data: payload });
  },

  xoa(id: string) {
    return request<void>({ url: `/khai-bao-luu-tru/${id}`, method: 'DELETE' });
  },

  danhDauDaKhaiBao(ids: string[]) {
    return request<number>({ url: '/khai-bao-luu-tru/danh-dau-da-khai-bao', method: 'POST', data: { ids } });
  },

  /** Tải file .xlsx và lưu xuống máy. */
  async xuatFile(filter: Omit<KhaiBaoLuuTruFilter, 'keyword'>) {
    try {
      const res = await http.get<Blob>('/khai-bao-luu-tru/xuat-file', {
        params: cleanParams(filter),
        responseType: 'blob',
        timeout: 60000,
      });
      const url = URL.createObjectURL(res.data);
      const a = document.createElement('a');
      a.href = url;
      a.download = `khai-bao-luu-tru-${filter.ngay ?? 'ton-dong'}.xlsx`;
      document.body.appendChild(a);
      a.click();
      a.remove();
      setTimeout(() => URL.revokeObjectURL(url), 1000);
    } catch (err) {
      throw await toBlobApiError(err);
    }
  },
};
