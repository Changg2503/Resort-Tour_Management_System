import http from './http';
import type {
  AdminTourBookingParams,
  BaseResponsePaging,
  BookingStatus,
  DatTourResponse,
  HuongDanVienResponse,
  LichKhoiHanhRequest,
  LichKhoiHanhResponse,
  TourRequest,
  TourResponse,
} from '../types';

/** UC04 — AdminTourController (/api/admin/...), chỉ ADMIN / MANAGER. */
export const adminTourService = {
  async getDanhSachTour(params: { keyword?: string; active?: boolean; page?: number; size?: number }) {
    const res = await http.get<BaseResponsePaging<TourResponse>>('/admin/tours', { params });
    return res.data;
  },

  async getChiTietTour(id: string): Promise<TourResponse> {
    const res = await http.get<TourResponse>(`/admin/tours/${id}`);
    return res.data;
  },

  async taoTour(data: TourRequest): Promise<TourResponse> {
    const res = await http.post<TourResponse>('/admin/tours', data);
    return res.data;
  },

  async capNhatTour(id: string, data: TourRequest): Promise<TourResponse> {
    const res = await http.put<TourResponse>(`/admin/tours/${id}`, data);
    return res.data;
  },

  async capNhatTrangThaiBan(id: string, active: boolean): Promise<TourResponse> {
    const res = await http.patch<TourResponse>(`/admin/tours/${id}/active`, null, { params: { active } });
    return res.data;
  },

  async xoaTour(id: string): Promise<void> {
    await http.delete(`/admin/tours/${id}`);
  },

  async taoLichKhoiHanh(tourId: string, data: LichKhoiHanhRequest): Promise<LichKhoiHanhResponse> {
    const res = await http.post<LichKhoiHanhResponse>(`/admin/tours/${tourId}/departures`, data);
    return res.data;
  },

  async capNhatLichKhoiHanh(id: string, data: LichKhoiHanhRequest): Promise<LichKhoiHanhResponse> {
    const res = await http.put<LichKhoiHanhResponse>(`/admin/tour-departures/${id}`, data);
    return res.data;
  },

  async xoaLichKhoiHanh(id: string): Promise<void> {
    await http.delete(`/admin/tour-departures/${id}`);
  },

  async getHuongDanVien(): Promise<HuongDanVienResponse[]> {
    const res = await http.get<HuongDanVienResponse[]>('/admin/tour-guides');
    return res.data;
  },

  async getKhachDatTour(params: AdminTourBookingParams): Promise<BaseResponsePaging<DatTourResponse>> {
    const res = await http.get<BaseResponsePaging<DatTourResponse>>('/admin/tour-bookings', { params });
    return res.data;
  },

  async getChiTietBooking(id: string): Promise<DatTourResponse> {
    const res = await http.get<DatTourResponse>(`/admin/tour-bookings/${id}`);
    return res.data;
  },

  async capNhatTrangThaiBooking(id: string, status: BookingStatus): Promise<DatTourResponse> {
    const res = await http.patch<DatTourResponse>(`/admin/tour-bookings/${id}/status`, null, { params: { status } });
    return res.data;
  },

  /**
   * Admin/Manager: chỉ được đặt CONFIRMED hoặc CANCELLED.
   * Gọi endpoint /api/dat-tour/admin/{id}/status.
   */
  async adminCapNhatTrangThai(id: string, status: BookingStatus): Promise<DatTourResponse> {
    const res = await http.put<DatTourResponse>(`/dat-tour/admin/${id}/status`, null, { params: { status } });
    return res.data;
  },

  /**
   * Hướng dẫn viên: cập nhật COMPLETED hoặc NO_SHOW sau chuyến đi.
   * Gọi endpoint /api/dat-tour/{id}/guide-update.
   */
  async guideCapNhatKetQua(id: string, status: BookingStatus): Promise<DatTourResponse> {
    const res = await http.put<DatTourResponse>(`/dat-tour/${id}/guide-update`, null, { params: { status } });
    return res.data;
  },
};

export default adminTourService;
