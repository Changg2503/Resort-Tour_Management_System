package com.dev.backend.dto.response;

import com.dev.backend.constant.enums.InvoiceStatus;
import com.dev.backend.constant.enums.PaymentMethod;
import com.dev.backend.constant.enums.SessionPaymentStatus;
import com.dev.backend.constant.enums.TableReservationStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class HoaDonPhienBanResponse {
    private String id;
    private String datBanId;
    private String invoiceNumber;
    private InvoiceStatus status;
    private TableReservationStatus sessionStatus;
    private BigDecimal totalAmount;
    private LocalDate reservationDate;
    private LocalTime slotStart;
    private LocalTime slotEnd;
    private String tableNumber;
    private String zone;
    private String contactName;
    private String contactPhone;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private List<HoaDonPhienBanKotResponse> kots;

    // Thanh toán hóa đơn phiên bàn
    private SessionPaymentStatus paymentStatus;
    /** Số tiền đã thu trực tiếp (tiền mặt / thẻ / chuyển khoản). */
    private BigDecimal paidAmount;
    /** Số tiền đã ghi nợ vào folio phòng. */
    private BigDecimal roomChargedAmount;
    private BigDecimal outstandingAmount;
    private PaymentMethod paidMethod;
    private String paymentCode;
    private LocalDateTime paidAt;
    /** Mã VietQR đang chờ khách chuyển khoản (paymentStatus = PENDING_TRANSFER). */
    private ThanhToanResponse pendingPayment;

    // Khách đang lưu trú — cho phép ghi nợ phòng
    private boolean chargeToRoomAvailable;
    private String roomBookingCode;
    private String roomNumber;
}
