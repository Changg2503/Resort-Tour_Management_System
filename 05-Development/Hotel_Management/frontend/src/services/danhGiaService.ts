import { request, toApiError } from './http';
import type { DanhGiaRequest, ModerateReviewRequest } from '../types';

export const danhGiaService = {
  /**
   * Gửi đánh giá cho Tour (Yêu cầu đăng nhập)
   */
  async submitReview(payload: DanhGiaRequest): Promise<any> {
    try {
      const data = await request<any>({
        url: '/reviews',
        method: 'POST',
        data: payload,
      });
      return data;
    } catch (err) {
      throw toApiError(err);
    }
  },

  /**
   * Kiểm duyệt đánh giá (Dành cho ADMIN)
   */
  async moderateReview(id: string, isVisible: boolean): Promise<any> {
    try {
      const data = await request<any>({
        url: `/reviews/admin/${id}/moderate`,
        method: 'PATCH',
        data: { isVisible } as ModerateReviewRequest,
      });
      return data;
    } catch (err) {
      throw toApiError(err);
    }
  }
};

export default danhGiaService;
