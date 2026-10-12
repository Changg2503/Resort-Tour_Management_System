package com.dev.backend.dto.response;

import com.dev.backend.constant.enums.BookingStatus;
import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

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

    // Thông tin lịch khởi hành
    private String lichKhoiHanhId;
    private LocalDate departureDate;
    private LocalTime departureTime;
    private String guideName;          // BR-LEGAL-17
    private String meetingPoint;

    // Thông tin booking
    private Integer numParticipants;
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

    // Trạng thái & QR
    private BookingStatus status;
    private String qrTicketCode;       // BR-BIZ-33
    /** Nội dung mã QR: TourBookingID | TourDate | ParticipantCount | chữ ký HMAC (BR-BIZ-33). */
    private String qrPayload;

    // UC18: khách đã gửi đánh giá cho booking này chưa
    private Boolean reviewed;
    private Integer myRating;

    private LocalDateTime createdAt;
    private LocalDateTime cancelledAt;

    /** Có khi booking online vừa tạo (không Charge to Room): QR SePay để thanh toán 100%. */
    private ThanhToanResponse payment;
}
