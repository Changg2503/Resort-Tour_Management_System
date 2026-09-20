import { request, toApiError } from './http';
import type { DatTourRequest, ManifestProjection } from '../types';

export const datTourService = {
  /**
   * Đặt tour (Yêu cầu đăng nhập)
   */
  async bookTour(payload: DatTourRequest): Promise<any> {
    try {
      const data = await request<any>({
        url: '/tour-bookings',
        method: 'POST',
        data: payload,
      });
      return data;
    } catch (err) {
      throw toApiError(err);
    }
  },

  /**
   * Lấy danh sách khách tham gia tour (Manifest) - Dành cho ADMIN / TOUR_GUIDE
   */
  async getManifest(date: string): Promise<ManifestProjection[]> {
    try {
      const data = await request<ManifestProjection[]>({
        url: `/tour-bookings/manifest?date=${date}`,
        method: 'GET',
      });
      return data;
    } catch (err) {
      throw toApiError(err);
    }
  }
};

export default datTourService;
