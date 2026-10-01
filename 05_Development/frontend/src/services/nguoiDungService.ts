import { request } from './http';
import type { NguoiDungResponse } from '../types/auth.interface';
import type {
  ChangePasswordRequest,
  MyAccountResponse,
  UpdateMyProfileRequest,
} from '../types/staff.interface';

/* =========================================================================
 * NguoiDungController — /api/user   (cần đăng nhập)
 *   GET  /api/user/me                  -> thông tin của chính mình (+ mustChangePassword)
 *   PUT  /api/user/me                  -> sửa họ tên / SĐT của chính mình
 *   POST /api/user/me/change-password  -> đổi mật khẩu (kể cả mật khẩu tạm)
 *   GET  /api/user/user/{id}           -> chính chủ hoặc ADMIN/MANAGER
 * Đã bỏ POST /api/user/update (lỗ hổng IDOR).
 * ======================================================================= */
export const nguoiDungService = {
  getMe() {
    return request<MyAccountResponse>({ url: '/user/me', method: 'GET' });
  },

  updateMe(payload: UpdateMyProfileRequest) {
    return request<MyAccountResponse>({ url: '/user/me', method: 'PUT', data: payload });
  },

  changePassword(payload: ChangePasswordRequest) {
    return request<null>({ url: '/user/me/change-password', method: 'POST', data: payload });
  },

  getById(id: string) {
    return request<NguoiDungResponse>({ url: `/user/user/${id}`, method: 'GET' });
  },
};

export default nguoiDungService;
