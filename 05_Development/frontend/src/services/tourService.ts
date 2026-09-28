import http from './http';
import type {
  BaseResponsePaging,
  DatTourRequest,
  DatTourResponse,
  PhongLuuTruResponse,
  TourResponse,
  TourSearchParams,
} from '../types';

/** UC15 / UC16 — TourController trả DTO trực tiếp (không bọc BaseResponse). */
export const tourService = {
  async getDanhSach(params: TourSearchParams = {}): Promise<BaseResponsePaging<TourResponse>> {
    const res = await http.get<BaseResponsePaging<TourResponse>>('/tours', { params });
    return res.data;
  },

  async getChiTiet(id: string): Promise<TourResponse> {
    const res = await http.get<TourResponse>(`/tours/${id}`);
    return res.data;
  },

  async datTour(data: DatTourRequest): Promise<DatTourResponse> {
    const res = await http.post<DatTourResponse>('/dat-tour', data);
    return res.data;
  },

  /** Lượt lưu trú CHECKED_IN (Charge to Room) — null nếu khách không đang ở resort. */
  async getPhongDangLuuTru(): Promise<PhongLuuTruResponse | null> {
    const res = await http.get<PhongLuuTruResponse | ''>('/dat-tour/phong-luu-tru');
    return res.status === 204 || !res.data ? null : res.data;
  },

  async getBookingCuaToi(): Promise<DatTourResponse[]> {
    const res = await http.get<DatTourResponse[]>('/dat-tour/my-bookings');
    return res.data;
  },

  async huyDatTour(code: string): Promise<DatTourResponse> {
    const res = await http.put<DatTourResponse>(`/dat-tour/${code}/cancel`);
    return res.data;
  },
};

export default tourService;
