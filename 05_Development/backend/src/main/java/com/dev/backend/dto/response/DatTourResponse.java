package com.dev.backend.dto.response;

import com.dev.backend.constant.enums.BookingStatus;
import com.dev.backend.constant.enums.DepartureStatus;
import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;

/**
 * UC16 — Đặt Tour du lịch: response sau khi booking thành công.
 */
@Data
@Builder
public class DatTourResponse {
    private String id;
    private String bookingCode;

    // Thông tin tour
    private String tourId;
    private String tourName;
    private String tourCode;
    /** UC16: lịch trình tour gửi kèm email xác nhận (thay cho vé QR). */
    private String itinerary;
    private BigDecimal durationHours;

    // Thông tin lịch khởi hành
    private String lichKhoiHanhId;
    private LocalDate departureDate;
    private LocalTime departureTime;
    private String guideName;          // BR-LEGAL-17
    /** UC16: số điện thoại HDV được phân công — gửi cho khách sau khi xác nhận booking. */
    private String guidePhone;
    /** UC16: email HDV được phân công. */
    private String guideEmail;
    /** UC17: trạng thái chuyến đi (khách chỉ được đánh giá khi chuyến đã COMPLETED — BR-BIZ-35). */
    private DepartureStatus departureStatus;
    private String meetingPoint;

    // Thông tin booking
    private Integer numParticipants;
    /** UC16: danh sách người tham gia. */
    private List<KhachThamGiaTourResponse> participants;
    private BigDecimal unitPrice;
    private BigDecimal totalAmount;
    private Boolean chargeToRoom;
    private String datPhongId;         // nếu chargeToRoom = true
    private String datPhongBookingCode;

    // Tài khoản khách đặt (Admin xem danh sách khách)
    private String customerId;
    private String customerName;
    private String customerEmail;
    private String customerPhone;

    // Thông tin liên hệ
    private String contactName;
    private String contactEmail;
    private String contactPhone;

    // Các thông tin cho HDV (Manifest)
    private String roomNumber;
    private String specialRequests;
    private String insuranceInfo;
    /** UC17: ghi chú điểm danh của HDV. */
    private String attendanceNote;

    // Trạng thái
    private BookingStatus status;

    // UC18: khách đã gửi đánh giá cho booking này chưa
    private Boolean reviewed;
    private String myReviewId;
    private Integer myRating;
    private String myComment;

    private LocalDateTime createdAt;
    private LocalDateTime cancelledAt;

    /** Có khi booking online vừa tạo (không Charge to Room): QR SePay để thanh toán 100%. */
    private ThanhToanResponse payment;
}
