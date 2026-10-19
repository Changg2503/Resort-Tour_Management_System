import { request } from './http';
import type { TongQuanResponse } from '../types';

/* =========================================================================
 * TongQuanController — /api/tong-quan
 *   GET /   -> số liệu trang Tổng quan theo vai trò
 *              (RECEPTIONIST | MANAGER | ADMIN | FNB_STAFF | TOUR_GUIDE)
 * ======================================================================= */

export const tongQuanService = {
  layTongQuan() {
    return request<TongQuanResponse>({ url: '/tong-quan', method: 'GET' });
  },
};
