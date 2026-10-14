package com.dev.backend.constant.enums;

/**
 * UC17 (BR17-12, BR17-13): lý do chuyến đi đã quá hạn điểm danh mà danh sách vẫn chưa đóng.
 *
 * <p>Dùng để giao diện hiển thị thông báo đúng tình huống thay vì một câu chung chung:
 * chuyến nào chỉ đang chờ hệ thống tự đóng, chuyến nào không có khách, chuyến nào HDV
 * chưa điểm danh hết, chuyến nào tất cả khách đều vắng.
 */
public enum AttendanceOverdueReason {

    /** Có ít nhất 1 đơn Có mặt → job tự đóng danh sách sẽ chuyển chuyến sang "Đã khởi hành" (BR17-12). */
    AUTO_CLOSING,

    /** Danh sách điểm danh trống: chuyến không có đơn CONFIRMED/COMPLETED/NO_SHOW nào. */
    NO_BOOKING,

    /** Còn đơn chưa điểm danh khi hết hạn và không có đơn nào Có mặt. */
    NOT_CHECKED_IN,

    /** Đã điểm danh hết nhưng tất cả đơn đều Vắng mặt (BR17-13). */
    ALL_ABSENT
}
