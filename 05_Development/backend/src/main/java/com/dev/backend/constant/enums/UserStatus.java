package com.dev.backend.constant.enums;

public enum UserStatus {
    /** Chờ xác thực email (BR-BIZ-04) */
    PENDING_VERIFICATION,
    ACTIVE,
    /** Khóa bảo mật sau 10 lần đăng nhập sai — chỉ Admin mở lại (BR-BIZ-02) */
    LOCKED,
    /** Admin vô hiệu hóa tài khoản nhân viên (UC03) */
    DISABLED,
    /** Đã ẩn danh hóa theo yêu cầu xóa dữ liệu (UC05) */
    ANONYMIZED
}
