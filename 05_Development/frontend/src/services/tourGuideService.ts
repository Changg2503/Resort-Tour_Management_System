import http from './http';
import type { DatTourResponse, LichKhoiHanhResponse, BookingStatus, ParticipantAttendance } from '../types';

/** Kết quả điểm danh HDV được chọn: Có mặt = COMPLETED, Vắng mặt = NO_SHOW (UC17). */
export type AttendanceStatus = Extract<BookingStatus, 'COMPLETED' | 'NO_SHOW'>;

export const tourGuideService = {
  /**
   * Lấy danh sách chuyến đi được phân công cho HDV theo ngày.
   * Nếu không truyền date, backend mặc định là ngày hôm nay.
   */
  async getMyDepartures(date?: string): Promise<LichKhoiHanhResponse[]> {
    const res = await http.get<LichKhoiHanhResponse[]>('/guide/my-departures', {
      params: date ? { date } : undefined,
    });
    return res.data;
  },

  /** UC17 — các chuyến được phân công từ hôm nay đến `days` ngày tới (tối đa 90). */
  async getMyUpcomingDepartures(days = 30): Promise<LichKhoiHanhResponse[]> {
    const res = await http.get<LichKhoiHanhResponse[]>('/guide/my-departures/upcoming', { params: { days } });
    return res.data;
  },

  /** Lấy danh sách đoàn khách của 1 chuyến đi (chỉ HDV được phân công mới xem được — BR-BIZ-34). */
  async getTourManifest(departureId: string): Promise<DatTourResponse[]> {
    const res = await http.get<DatTourResponse[]>(`/guide/departures/${departureId}/manifest`);
    return res.data;
  },

  /** UC17 — điểm danh một đơn: Có mặt (COMPLETED) / Vắng mặt (NO_SHOW). */
  async diemDanh(id: string, status: AttendanceStatus): Promise<DatTourResponse> {
    const res = await http.put<DatTourResponse>(`/dat-tour/${id}/guide-update`, null, { params: { status } });
    return res.data;
  },

  /** UC17 — điểm danh từng người tham gia; trạng thái đơn backend tự suy ra theo cả đoàn. */
  async diemDanhKhach(bookingId: string, participantId: string, status: ParticipantAttendance): Promise<DatTourResponse> {
    const res = await http.put<DatTourResponse>(
      `/dat-tour/${bookingId}/participants/${participantId}/attendance`, null, { params: { status } },
    );
    return res.data;
  },

  /** UC17 — ghi chú điểm danh của HDV cho một đơn (rỗng = xóa ghi chú). */
  async capNhatGhiChuDiemDanh(id: string, attendanceNote: string): Promise<DatTourResponse> {
    const res = await http.put<DatTourResponse>(`/dat-tour/${id}/attendance-note`, { attendanceNote });
    return res.data;
  },

  /** UC17 — đóng danh sách điểm danh & khởi hành (ghi thời gian khởi hành thực tế). */
  async dongDanhSachDiemDanh(departureId: string): Promise<LichKhoiHanhResponse> {
    const res = await http.put<LichKhoiHanhResponse>(`/guide/departures/${departureId}/close-attendance`);
    return res.data;
  },

  /** UC17 — kết thúc tour (ghi thời gian hoàn thành thực tế, mời khách có mặt đánh giá). */
  async hoanThanhChuyenDi(departureId: string): Promise<LichKhoiHanhResponse> {
    const res = await http.put<LichKhoiHanhResponse>(`/guide/departures/${departureId}/complete`);
    return res.data;
  },
};

export default tourGuideService;
