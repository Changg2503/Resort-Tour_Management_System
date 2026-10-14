package com.dev.backend.dto.response;

import com.dev.backend.constant.enums.AttendanceOverdueReason;
import com.dev.backend.constant.enums.DepartureStatus;
import lombok.Builder;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

@Data
@Builder
public class LichKhoiHanhResponse {
    private String id;
    private String tourName;
    /** UC17: để HDV mở thông tin tour của chuyến được phân công. */
    private String tourId;
    private String tourCode;
    private LocalDate departureDate;
    private LocalTime departureTime;
    private Integer capacity;
    private Integer bookedSeats;
    private Integer availableSlots;   // capacity - bookedSeats
    private DepartureStatus status;
    private String guideName;          // BR-LEGAL-17: Thông tin HDV
    private String guideId;
    /** UC17: thời gian khởi hành thực tế (HDV đóng danh sách điểm danh). */
    private LocalDateTime actualDepartureAt;
    /** UC17: thời gian hoàn thành thực tế (HDV kết thúc tour). */
    private LocalDateTime actualCompletionAt;
    /** UC17 (BR17-12): hạn chót điểm danh = giờ khởi hành + 30 phút (lịch chưa có giờ: 23:59 ngày khởi hành). */
    private LocalDateTime attendanceDeadline;
    /** UC17: đã quá hạn điểm danh mà danh sách vẫn chưa đóng (BR17-12, BR17-13). */
    private Boolean attendanceOverdue;
    /**
     * UC17: lý do cụ thể chuyến quá hạn điểm danh — chờ hệ thống tự đóng / không có khách /
     * chưa điểm danh hết / tất cả khách vắng mặt. NULL khi chuyến không quá hạn.
     */
    private AttendanceOverdueReason attendanceOverdueReason;
    /** UC17: tổng số đơn trong danh sách điểm danh (CONFIRMED/COMPLETED/NO_SHOW); chỉ có khi chuyến quá hạn. */
    private Integer attendanceTotal;
    /** UC17: số đơn Có mặt (COMPLETED); chỉ có khi chuyến quá hạn. */
    private Integer attendancePresent;
    /** UC17: số đơn Vắng mặt (NO_SHOW); chỉ có khi chuyến quá hạn. */
    private Integer attendanceAbsent;
    /** UC17: số đơn chưa điểm danh (CONFIRMED); chỉ có khi chuyến quá hạn. */
    private Integer attendancePending;
}
