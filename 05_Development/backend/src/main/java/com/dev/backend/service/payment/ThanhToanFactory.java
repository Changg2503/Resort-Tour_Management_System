package com.dev.backend.service.payment;

import com.dev.backend.config.SepayProperties;
import com.dev.backend.constant.enums.PaymentMethod;
import com.dev.backend.constant.enums.PaymentScope;
import com.dev.backend.constant.enums.PaymentStatus;
import com.dev.backend.dto.response.ThanhToanResponse;
import com.dev.backend.entity.DatPhong;
import com.dev.backend.entity.DatTour;
import com.dev.backend.entity.DonMon;
import com.dev.backend.entity.ThanhToan;
import com.dev.backend.repository.ThanhToanRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.util.UriComponentsBuilder;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.Locale;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Tạo bản ghi thanh_toan và dựng thông tin VietQR SePay.
 * Chỉ phụ thuộc repository + cấu hình để DatPhongService / TourService dùng
 * được mà không bị vòng phụ thuộc bean.
 */
@Component
@RequiredArgsConstructor
public class ThanhToanFactory {

    /** Bỏ O/0/I/1 để khách gõ tay nội dung chuyển khoản không nhầm. */
    private static final String CODE_CHARS = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
    public static final int CODE_SUFFIX_LENGTH = 8;
    private static final SecureRandom RANDOM = new SecureRandom();

    private final SepayProperties props;
    private final ThanhToanRepository thanhToanRepository;

    /**
     * PAY-01: yêu cầu thanh toán 100% tiền phòng; mở lại đơn thì trả đúng mã cũ còn
     * hiệu lực.
     */
    public ThanhToan taoHoacLayChoDatPhong(DatPhong datPhong) {
        return thanhToanRepository
                .findFirstByDatPhong_IdAndStatusOrderByCreatedAtDesc(datPhong.getId(), PaymentStatus.INITIATED)
                .orElseGet(() -> thanhToanRepository.save(ThanhToan.builder()
                        .paymentCode(generatePaymentCode())
                        .paymentScope(PaymentScope.ROOM_PREPAID)
                        .datPhong(datPhong)
                        .method(PaymentMethod.BANK_TRANSFER)
                        .amount(soTienCanThu(datPhong.getEstimatedTotal()))
                        .createdAt(LocalDateTime.now())
                        .build()));
    }

    /** PAY-01: yêu cầu thanh toán 100% tiền tour. */
    public ThanhToan taoHoacLayChoDatTour(DatTour datTour) {
        BigDecimal total = datTour.getUnitPrice().multiply(BigDecimal.valueOf(datTour.getNumParticipants()));
        return thanhToanRepository
                .findFirstByDatTour_IdAndStatusOrderByCreatedAtDesc(datTour.getId(), PaymentStatus.INITIATED)
                .orElseGet(() -> thanhToanRepository.save(ThanhToan.builder()
                        .paymentCode(generatePaymentCode())
                        .paymentScope(PaymentScope.TOUR_DIRECT)
                        .datTour(datTour)
                        .method(PaymentMethod.BANK_TRANSFER)
                        .amount(soTienCanThu(total))
                        .createdAt(LocalDateTime.now())
                        .build()));
    }

    /**
     * PAY-07: lễ tân thu tiền mặt / thẻ tại quầy — ghi nhận ngay là đã thanh toán.
     */
    public ThanhToan ghiNhanThuTaiQuay(DatPhong datPhong, PaymentMethod method) {
        LocalDateTime now = LocalDateTime.now();
        return thanhToanRepository.save(ThanhToan.builder()
                .paymentCode(generatePaymentCode())
                .paymentScope(PaymentScope.ROOM_PREPAID)
                .datPhong(datPhong)
                .method(method)
                .amount(roundVnd(datPhong.getEstimatedTotal()))
                .status(PaymentStatus.SUCCEEDED)
                .paidAt(now)
                .createdAt(now)
                .build());
    }

    /**
     * Hóa đơn phiên bàn nhà hàng: tạo mã VietQR chờ chuyển khoản. thanh_toan chỉ có don_mon_id nên
     * neo vào KOT đầu tiên của phiên, số tiền là tổng cả phiên.
     */
    public ThanhToan taoChoPhienBan(DonMon kotNeo, BigDecimal total) {
        return thanhToanRepository.save(ThanhToan.builder()
                .paymentCode(generatePaymentCode())
                .paymentScope(PaymentScope.FNB_DIRECT)
                .donMon(kotNeo)
                .method(PaymentMethod.BANK_TRANSFER)
                .amount(soTienCanThu(total))
                .createdAt(LocalDateTime.now())
                .build());
    }

    /** Hóa đơn phiên bàn: nhân viên thu tiền mặt / thẻ — ghi nhận ngay là đã thanh toán. */
    public ThanhToan ghiNhanThuPhienBan(DonMon kotNeo, PaymentMethod method, BigDecimal total) {
        LocalDateTime now = LocalDateTime.now();
        return thanhToanRepository.save(ThanhToan.builder()
                .paymentCode(generatePaymentCode())
                .paymentScope(PaymentScope.FNB_DIRECT)
                .donMon(kotNeo)
                .method(method)
                .amount(roundVnd(total))
                .status(PaymentStatus.SUCCEEDED)
                .paidAt(now)
                .createdAt(now)
                .build());
    }

    /**
     * Đọc trạng thái theo mã trong transaction riêng (DTO có truy cập quan hệ
     * lazy).
     */
    @Transactional(readOnly = true)
    public Optional<ThanhToanResponse> timTheoMa(String paymentCode) {
        return thanhToanRepository.findByPaymentCode(paymentCode).map(this::toResponse);
    }

    public ThanhToanResponse toResponse(ThanhToan tt) {
        String bookingCode = tt.getDatPhong() != null ? tt.getDatPhong().getBookingCode()
                : tt.getDatTour() != null ? tt.getDatTour().getBookingCode() : null;
        String bookingStatus = tt.getDatPhong() != null && tt.getDatPhong().getStatus() != null
                ? tt.getDatPhong().getStatus().name()
                : tt.getDatTour() != null && tt.getDatTour().getStatus() != null
                ? tt.getDatTour().getStatus().name() : null;

        PaymentStatus displayStatus = tt.getStatus();
        // Dual-check: Nếu đơn đặt phòng cha đã CONFIRMED mà session payment này vẫn là INITIATED -> coi như CANCELLED để dẹp popup
        if (displayStatus == PaymentStatus.INITIATED && "CONFIRMED".equalsIgnoreCase(bookingStatus)) {
            displayStatus = PaymentStatus.CANCELLED;
        }

        return ThanhToanResponse.builder()
                .paymentCode(tt.getPaymentCode())
                .scope(tt.getPaymentScope())
                .status(displayStatus)
                .amount(tt.getAmount())
                .bookingCode(bookingCode)
                .bookingStatus(bookingStatus)
                .bankCode(props.getBankCode())
                .accountNumber(props.getAccountNumber())
                .accountHolder(props.getAccountHolder())
                .qrUrl(buildQrUrl(tt))
                .expiresAt(tt.getCreatedAt() != null ? tt.getCreatedAt().plusMinutes(props.getHoldMinutes()) : null)
                .paidAt(tt.getPaidAt())
                .testMode(props.isTestMode())
                .build();
    }

    /**
     * Tìm mã PNXXXXXXXX trong các chuỗi (field code SePay tách sẵn, rồi tới nội
     * dung chuyển khoản).
     */
    public String extractPaymentCode(String... sources) {
        Pattern pattern = Pattern.compile(
                Pattern.quote(props.getPaymentCodePrefix().toUpperCase(Locale.ROOT)) + "[A-Z0-9]{" + CODE_SUFFIX_LENGTH
                        + "}");
        for (String source : sources) {
            if (source == null)
                continue;
            Matcher m = pattern.matcher(source.toUpperCase(Locale.ROOT));
            if (m.find())
                return m.group();
        }
        return null;
    }

    private String buildQrUrl(ThanhToan tt) {
        return UriComponentsBuilder.fromUriString("https://qr.sepay.vn/img")
                .queryParam("acc", props.getAccountNumber())
                .queryParam("bank", props.getBankCode())
                .queryParam("amount", tt.getAmount().toBigInteger())
                .queryParam("des", tt.getPaymentCode())
                // .queryParam("template", "qronly")
                .encode()
                .toUriString();
    }

    private String generatePaymentCode() {
        StringBuilder sb = new StringBuilder(props.getPaymentCodePrefix().toUpperCase(Locale.ROOT));
        for (int i = 0; i < CODE_SUFFIX_LENGTH; i++) {
            sb.append(CODE_CHARS.charAt(RANDOM.nextInt(CODE_CHARS.length())));
        }
        return sb.toString();
    }

    /** Số tiền ghi trên QR: 100% tổng tiền, hoặc số tiền thử nghiệm khi bật app.payment.sepay.test-amount (chỉ demo). */
    public BigDecimal soTienCanThu(BigDecimal total) {
        return props.isTestMode() ? BigDecimal.valueOf(props.getTestAmount()) : roundVnd(total);
    }

    /** VND không có số lẻ — làm tròn để khớp số tiền trên QR và trong webhook. */
    private static BigDecimal roundVnd(BigDecimal value) {
        return (value != null ? value : BigDecimal.ZERO).setScale(0, RoundingMode.HALF_UP);
    }
}
