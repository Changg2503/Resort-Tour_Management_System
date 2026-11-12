package com.dev.backend.constant.enums;

/**
 * Hành động được ghi vào nhat_ky_kiem_toan (BR-LEGAL-05).
 * Thêm hằng mới ở cuối nhóm tương ứng, KHÔNG đổi tên hằng đã có (dữ liệu lưu dạng chuỗi).
 */
public enum AuditAction {
    // UC01 — xác thực
    REGISTER,
    EMAIL_VERIFIED,
    LOGIN_SUCCESS,
    LOGIN_FAILED,
    ACCOUNT_TEMP_LOCKED,
    ACCOUNT_LOCKED,
    LOGOUT,
    TOKEN_REFRESH_REUSE_DETECTED,
    PASSWORD_CHANGED,
    /** Quên mật khẩu: đã gửi mật khẩu tạm qua email (hoặc báo nhân viên liên hệ quản trị viên). */
    PASSWORD_RESET_REQUESTED,
    /** Quên mật khẩu: lần đầu đăng nhập bằng mật khẩu tạm -> mật khẩu tạm thay mật khẩu cũ. */
    PASSWORD_RESET_COMPLETED,

    // UC02 — hồ sơ & giấy tờ định danh
    PROFILE_UPDATE,
    IDENTITY_UPDATE,
    ID_DOCUMENT_UPLOAD,
    ID_DOCUMENT_VIEW,
    ID_DOCUMENT_DELETE,
    IDENTITY_VIEW,
    CONSENT_GRANTED,
    CONSENT_REVOKED,

    // UC03 — quản lý nhân viên
    STAFF_CREATE,
    STAFF_UPDATE,
    STAFF_ROLE_CHANGE,
    STAFF_STATUS_CHANGE,
    STAFF_PASSWORD_RESET,

    // UC05 — quyền xóa dữ liệu
    DATA_ERASURE_REQUESTED,
    DATA_ERASURE_APPROVED,
    DATA_ERASURE_REJECTED,
    DATA_ERASURE_EXECUTED,
    DATA_ERASURE_ESCALATED,
    ID_DOCUMENT_RETENTION_PURGE,
    /** Thực thi ẩn danh hóa thất bại (giữ PROCESSING, job thử lại — BR-LEGAL-03). */
    DATA_ERASURE_EXECUTION_FAILED,

    // Tự động xóa dữ liệu cá nhân theo đơn (04_Implement/08_Data_Erasure_Request_Design.md)
    PERSONAL_DATA_PURGE_SCHEDULED,
    PERSONAL_DATA_PURGED,
    PERSONAL_DATA_PURGE_HELD,
    PERSONAL_DATA_PURGE_RELEASED,
    /** Lễ tân đánh dấu khách yêu cầu xóa ngay, chờ ADMIN thực hiện. */
    PERSONAL_DATA_PURGE_REQUESTED,
    /** Một mục hàng chờ lỗi liên tiếp tới ngưỡng cảnh báo — cần admin xem last_error. */
    PERSONAL_DATA_PURGE_STUCK,

    // Thanh toán SePay (PAY-01..11)
    PAYMENT_SUCCEEDED,
    PAYMENT_EXPIRED,
    /** Khách tự bỏ đơn CHƯA thanh toán (nhả phòng / chỗ tour ngay). Đơn đã thanh toán không hủy được. */
    PAYMENT_CANCELLED_BY_CUSTOMER,
    PAYMENT_COUNTER_CONFIRMED,
    BOOKING_LOOKUP,
    /** Hóa đơn phiên bàn nhà hàng được ghi nợ vào folio phòng của khách đang lưu trú. */
    FNB_SESSION_CHARGED_TO_ROOM,
    // UC17 — điểm danh & trạng thái chuyến đi tour
    TOUR_ATTENDANCE_CLOSED,
    TOUR_COMPLETED,
    /** Hệ thống tự đóng danh sách điểm danh khi quá giờ khởi hành + 30 phút (BR17-12). */
    TOUR_ATTENDANCE_AUTO_CLOSED,

    // Khai báo lưu trú (Luật Cư trú Điều 30, BR-LEGAL-11..14)
    RESIDENCE_DECLARATION_CREATE,
    RESIDENCE_DECLARATION_UPDATE,
    RESIDENCE_DECLARATION_DELETE,
    /** Xuất file danh sách khai báo (chứa số giấy tờ đầy đủ). */
    RESIDENCE_DECLARATION_EXPORT,
    /** Lễ tân xác nhận đã gửi thông báo lưu trú cho công an cấp xã. */
    RESIDENCE_DECLARATION_SUBMITTED
}
