package com.dev.backend.service;

import com.dev.backend.entity.NguoiDung;

/**
 * BR-BIZ-03 — quản lý refresh token (7 ngày, HttpOnly cookie). Dev C cài đặt RefreshTokenServiceImpl.
 * Các module khác (UC03 vô hiệu hóa nhân viên, UC05 xóa dữ liệu) chỉ gọi revokeAllForUser.
 */
public interface RefreshTokenService {

    /** Sinh refresh token mới cho user, lưu SHA-256 vào DB, trả về token gốc (để đặt vào cookie). */
    String issue(NguoiDung user);

    /**
     * Kiểm tra token (chưa thu hồi, chưa hết hạn), thu hồi token cũ và sinh token mới (rotation).
     * Nếu token đã bị thu hồi mà vẫn được dùng lại -> thu hồi toàn bộ token của user (reuse detection).
     * @return kết quả gồm user và token mới
     * @throws com.dev.backend.exception.customize.CommonException 401 nếu token không hợp lệ
     */
    RotationResult rotate(String rawToken);

    /** Thu hồi 1 token (logout). Không lỗi nếu token không tồn tại. */
    void revoke(String rawToken);

    /** Thu hồi mọi token còn hiệu lực của user (đổi mật khẩu, vô hiệu hóa, ẩn danh hóa). */
    void revokeAllForUser(String userId);

    record RotationResult(NguoiDung user, String newRawToken) {
    }
}
