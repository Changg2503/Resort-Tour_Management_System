import http from './http';
import type { BaseResponsePaging, CapNhatDanhGiaRequest, DanhGiaRequest, DanhGiaResponse, ReviewStatus } from '../types';

/** UC18 / UC19 — DanhGiaController trả DTO trực tiếp (không bọc BaseResponse). */
export const danhGiaService = {
  /** Public: đánh giá đã duyệt của một tour. */
  async getDanhGiaTour(tourId: string, page = 0, size = 10): Promise<BaseResponsePaging<DanhGiaResponse>> {
    const res = await http.get<BaseResponsePaging<DanhGiaResponse>>(`/tours/${tourId}/danh-gia`, {
      params: { page, size },
    });
    return res.data;
  },

  /** UC18: khách gửi đánh giá cho booking tour đã hoàn thành. */
  async guiDanhGia(data: DanhGiaRequest): Promise<DanhGiaResponse> {
    const res = await http.post<DanhGiaResponse>('/danh-gia', data);
    return res.data;
  },

  /** UC18: khách chỉnh sửa đánh giá đã gửi trước đó. */
  async suaDanhGia(id: string, data: CapNhatDanhGiaRequest): Promise<DanhGiaResponse> {
    const res = await http.put<DanhGiaResponse>(`/danh-gia/${id}`, data);
    return res.data;
  },

  /** UC18 / UC19: xóa đánh giá. */
  async xoaDanhGia(id: string): Promise<void> {
    await http.delete(`/danh-gia/${id}`);
  },

  /** UC19: danh sách đánh giá cho Admin/Manager, ưu tiên chờ duyệt. */
  async getDanhSachAdmin(params: { status?: ReviewStatus; page?: number; size?: number }) {
    const res = await http.get<BaseResponsePaging<DanhGiaResponse>>('/admin/danh-gia', { params });
    return res.data;
  },

  /** UC19: duyệt (approved = true) hoặc ẩn (approved = false). */
  async duyetDanhGia(id: string, approved: boolean): Promise<DanhGiaResponse> {
    const res = await http.put<DanhGiaResponse>(`/admin/danh-gia/${id}/duyet`, null, { params: { approved } });
    return res.data;
  },
};

export default danhGiaService;
