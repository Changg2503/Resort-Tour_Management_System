import { request, toApiError } from './http';
import type { BaseFilterRequest, BaseResponsePaging, TourResponse, TourRequest } from '../types';

export const tourService = {
  /**
   * Lấy danh sách tour theo bộ lọc (có phân trang)
   */
  async getTourList(payload: BaseFilterRequest): Promise<BaseResponsePaging<TourResponse>> {
    try {
      const data = await request<BaseResponsePaging<TourResponse>>({
        url: '/tours/filter',
        method: 'POST',
        data: payload,
      });
      return data;
    } catch (err) {
      throw toApiError(err);
    }
  },

  /**
   * Lấy chi tiết 1 tour theo ID
   */
  async getTourDetail(id: string): Promise<TourResponse> {
    try {
      const data = await request<TourResponse>({
        url: `/tours/${id}`,
        method: 'GET',
      });
      return data;
    } catch (err) {
      throw toApiError(err);
    }
  },

  /**
   * Tạo tour mới (Dành cho ADMIN)
   */
  async createTour(payload: TourRequest): Promise<TourResponse> {
    try {
      const data = await request<TourResponse>({
        url: '/tours',
        method: 'POST',
        data: payload,
      });
      return data;
    } catch (err) {
      throw toApiError(err);
    }
  },

  /**
   * Cập nhật tour (Dành cho ADMIN)
   */
  async updateTour(id: string, payload: Partial<TourRequest>): Promise<TourResponse> {
    try {
      const data = await request<TourResponse>({
        url: `/tours/${id}`,
        method: 'PATCH',
        data: payload,
      });
      return data;
    } catch (err) {
      throw toApiError(err);
    }
  },

  /**
   * Xóa tour (Dành cho ADMIN)
   */
  async deleteTour(id: string): Promise<void> {
    try {
      await request<void>({
        url: `/tours/${id}`,
        method: 'DELETE',
      });
    } catch (err) {
      throw toApiError(err);
    }
  }
};

export default tourService;
