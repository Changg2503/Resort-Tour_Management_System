import http from './http';
import type { DatTourResponse, LichKhoiHanhResponse, BookingStatus } from '../types';

export const tourGuideService = {
  /**
   * Lấy danh sách chuyến đi được phân công trong ngày cho HDV.
   * Nếu date null, backend tự mặc định là ngày hôm nay.
   */
  async getMyDepartures(date?: string): Promise<LichKhoiHanhResponse[]> {
    const res = await http.get<LichKhoiHanhResponse[]>('/guide/my-departures', {
      params: date ? { date } : undefined,
    });
    return res.data;
  },

  /**
   * Lấy danh sách khách (Manifest) của 1 chuyến đi (chỉ HDV được phân công mới xem được).
   */
  async getTourManifest(departureId: string): Promise<DatTourResponse[]> {
    const res = await http.get<DatTourResponse[]>(`/guide/departures/${departureId}/manifest`);
    return res.data;
  },

  /**
   * Hướng dẫn viên cập nhật COMPLETED hoặc NO_SHOW sau chuyến đi.
   */
  async guideCapNhatKetQua(id: string, status: BookingStatus): Promise<DatTourResponse> {
    const res = await http.put<DatTourResponse>(`/dat-tour/${id}/guide-update`, null, { params: { status } });
    return res.data;
  },

  /**
   * Hướng dẫn viên kết thúc toàn bộ chuyến đi.
   */
  async hoanThanhChuyenDi(departureId: string): Promise<void> {
    await http.put(`/guide/departures/${departureId}/complete`);
  },
};

export default tourGuideService;
