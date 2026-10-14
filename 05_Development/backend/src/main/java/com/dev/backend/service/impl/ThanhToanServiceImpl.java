package com.dev.backend.service.impl;

import com.dev.backend.constant.enums.AuditAction;
import com.dev.backend.constant.enums.BookingStatus;
import com.dev.backend.constant.enums.PaymentStatus;
import com.dev.backend.dto.request.SepayWebhookPayload;
import com.dev.backend.dto.request.TaoThanhToanRequest;
import com.dev.backend.dto.request.TraCuuDonRequest;
import com.dev.backend.dto.response.SepayTransactionListResponse;
import com.dev.backend.dto.response.ThanhToanResponse;
import com.dev.backend.dto.response.TraCuuDonResponse;
import com.dev.backend.entity.ChiTietDatPhong;
import com.dev.backend.entity.DatPhong;
import com.dev.backend.entity.DatTour;
import com.dev.backend.entity.LichKhoiHanhTour;
import com.dev.backend.entity.NguoiDung;
import com.dev.backend.entity.ThanhToan;
import com.dev.backend.exception.customize.CommonException;
import com.dev.backend.repository.DatPhongRepository;
import com.dev.backend.repository.DatTourRepository;
import com.dev.backend.repository.ThanhToanRepository;
import com.dev.backend.security.SecurityUtils;
import com.dev.backend.service.AuditLogService;
import com.dev.backend.service.ThanhToanService;
import com.dev.backend.service.payment.PaymentConfirmer;
import com.dev.backend.service.payment.PaymentExpirer;
import com.dev.backend.service.payment.SepayApiClient;
import com.dev.backend.service.payment.ThanhToanFactory;
import com.dev.backend.config.SepayProperties;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.Locale;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class ThanhToanServiceImpl implements ThanhToanService {

    private static final String[] STAFF_ROLES = {"RECEPTIONIST", "MANAGER", "ADMIN"};
    private static final String NOT_FOUND_LOOKUP = "Không tìm thấy đơn phù hợp với mã đơn và email đã nhập";

    private final ThanhToanRepository thanhToanRepository;
    private final DatPhongRepository datPhongRepository;
    private final DatTourRepository datTourRepository;
    private final ThanhToanFactory thanhToanFactory;
    private final PaymentConfirmer paymentConfirmer;
    private final PaymentExpirer paymentExpirer;
    private final SepayApiClient sepayApiClient;
    private final SepayProperties sepayProperties;
    private final AuditLogService auditLogService;

    @Override
    @Transactional
    public ThanhToanResponse layHoacTaoThanhToan(TaoThanhToanRequest request) {
        return switch (request.getLoai()) {
            case DAT_PHONG -> {
                DatPhong dp = datPhongRepository.findById(request.getDoiTuongId())
                        .orElseThrow(() -> new CommonException(HttpStatus.NOT_FOUND, "Không tìm thấy đơn đặt phòng"));
                assertOwnerOrStaff(dp.getNguoiDung());
                assertChoThanhToan(dp.getStatus());
                yield thanhToanFactory.toResponse(thanhToanFactory.taoHoacLayChoDatPhong(dp));
            }
            case DAT_TOUR -> {
                DatTour dt = datTourRepository.findById(request.getDoiTuongId())
                        .orElseThrow(() -> new CommonException(HttpStatus.NOT_FOUND, "Không tìm thấy booking tour"));
                assertOwnerOrStaff(dt.getNguoiDung());
                assertChoThanhToan(dt.getStatus());
                if (Boolean.TRUE.equals(dt.getChargeToRoom())) {
                    throw new CommonException("Tour ghi vào hóa đơn phòng sẽ thanh toán khi trả phòng");   // PAY-06
                }
                yield thanhToanFactory.toResponse(thanhToanFactory.taoHoacLayChoDatTour(dt));
            }
        };
    }

    @Override
    public ThanhToanResponse layTrangThai(String paymentCode) {
        return thanhToanFactory.timTheoMa(normalizeCode(paymentCode))
                .orElseThrow(() -> new CommonException(HttpStatus.NOT_FOUND, "Không tìm thấy giao dịch"));
    }

    /**
     * Không chạy trong transaction: gọi HTTP ra SePay trước, sau đó PaymentConfirmer mới mở transaction + khóa dòng
     * — tránh giữ lock DB trong lúc chờ mạng.
     */
    @Override
    public ThanhToanResponse kiemTraQuaSepay(String paymentCode) {
        String code = normalizeCode(paymentCode);
        ThanhToan tt = thanhToanRepository.findByPaymentCode(code)
                .orElseThrow(() -> new CommonException(HttpStatus.NOT_FOUND, "Không tìm thấy giao dịch"));
        if (tt.getStatus() == PaymentStatus.INITIATED && sepayProperties.isMockSuccess()) {
            // TẠM THỜI (dev): giả lập SePay báo nhận đủ tiền — vẫn đi qua PaymentConfirmer để xác nhận đơn như thật
            log.warn("[MOCK PAYMENT] Giả lập thanh toán thành công cho mã {} ({} VND)", code, tt.getAmount());
            paymentConfirmer.confirm(code, tt.getAmount(), "MOCK-" + code, null);
            return layTrangThai(code);
        }
        if (tt.getStatus() == PaymentStatus.INITIATED) {
            for (SepayTransactionListResponse.Transaction t : sepayApiClient.layGiaoDichGanDay()) {
                BigDecimal amountIn = parseAmount(t.amountIn());
                if (amountIn.signum() > 0 && code.equals(thanhToanFactory.extractPaymentCode(t.code(), t.transactionContent()))) {
                    paymentConfirmer.confirm(code, amountIn, "SEPAY-" + t.id(), null);
                    break;
                }
            }
        }
        return layTrangThai(code);
    }

    @Override
    public ThanhToanResponse huyDonChuaThanhToan(String paymentCode) {
        String code = normalizeCode(paymentCode);
        ThanhToan tt = thanhToanRepository.findByPaymentCode(code)
                .orElseThrow(() -> new CommonException(HttpStatus.NOT_FOUND, "Không tìm thấy giao dịch"));
        if (tt.getStatus() == PaymentStatus.SUCCEEDED) {
            throw new CommonException(HttpStatus.CONFLICT, "Đơn đã thanh toán — không hỗ trợ hủy hoặc hoàn tiền");
        }
        if (!paymentExpirer.cancelByCustomer(code)) {
            // Đã hết hạn / đã bỏ trước đó, hoặc tiền vừa về đúng lúc bấm (PaymentConfirmer thắng khóa dòng)
            ThanhToanResponse latest = layTrangThai(code);
            if (latest.getStatus() == PaymentStatus.SUCCEEDED) {
                throw new CommonException(HttpStatus.CONFLICT, "Đơn vừa được thanh toán thành công — không thể hủy");
            }
            return latest;
        }
        return layTrangThai(code);
    }

    @Override
    public void xuLyWebhook(SepayWebhookPayload p, String rawJson) {
        if (!"in".equalsIgnoreCase(p.getTransferType()) || p.getId() == null || p.getTransferAmount() == null) {
            return;
        }
        String code = thanhToanFactory.extractPaymentCode(p.getCode(), p.getContent());
        if (code == null) {
            log.warn("SePay webhook {}: không tìm thấy mã thanh toán trong nội dung chuyển khoản", p.getId());
            return;
        }
        paymentConfirmer.confirm(code, BigDecimal.valueOf(p.getTransferAmount()), "SEPAY-" + p.getId(), rawJson);
    }

    @Override
    @Transactional(readOnly = true)
    public TraCuuDonResponse traCuuDon(TraCuuDonRequest request) {
        String bookingCode = request.bookingCode().trim().toUpperCase(Locale.ROOT);
        String email = request.email().trim();

        TraCuuDonResponse result = datPhongRepository.findByBookingCode(bookingCode)
                .filter(dp -> email.equalsIgnoreCase(dp.getContactEmail()))
                .map(this::toLookup)
                .or(() -> datTourRepository.findByBookingCode(bookingCode)
                        .filter(dt -> email.equalsIgnoreCase(dt.getContactEmail()))
                        .map(this::toLookup))
                // Sai mã hay sai email đều cùng một thông báo — không lộ mã đơn nào tồn tại
                .orElseThrow(() -> new CommonException(HttpStatus.NOT_FOUND, NOT_FOUND_LOOKUP));

        auditLogService.logAs(null, null, AuditAction.BOOKING_LOOKUP, result.getLoaiDon(), bookingCode, "source=tra-cuu-don");
        return result;
    }

    // ─────────────────────────────────────────────────────────────────────

    private TraCuuDonResponse toLookup(DatPhong dp) {
        ChiTietDatPhong ct = dp.getDetails().isEmpty() ? null : dp.getDetails().get(0);
        return TraCuuDonResponse.builder()
                .loaiDon("PHONG")
                .bookingCode(dp.getBookingCode())
                .status(dp.getStatus())
                .tenDichVu(ct != null && ct.getHangPhong() != null ? ct.getHangPhong().getName() : null)
                .ngayBatDau(dp.getCheckInDate())
                .ngayKetThuc(dp.getCheckOutDate())
                .soKhach(dp.getNumAdults() + (dp.getNumChildren() != null ? dp.getNumChildren() : 0))
                .tongTien(dp.getEstimatedTotal())
                .daThanhToan(dp.getDepositAmount())
                .contactNameMasked(maskName(dp.getContactName()))
                .contactPhoneMasked(maskPhone(dp.getContactPhone()))
                .paymentCode(dp.getStatus() == BookingStatus.PENDING
                        ? thanhToanRepository.findFirstByDatPhong_IdAndStatusOrderByCreatedAtDesc(dp.getId(), PaymentStatus.INITIATED)
                                .map(ThanhToan::getPaymentCode).orElse(null)
                        : null)
                .build();
    }

    private TraCuuDonResponse toLookup(DatTour dt) {
        LichKhoiHanhTour lich = dt.getLichKhoiHanh();
        boolean paid = dt.getStatus() != BookingStatus.PENDING && dt.getStatus() != BookingStatus.CANCELLED;
        BigDecimal total = dt.getUnitPrice().multiply(BigDecimal.valueOf(dt.getNumParticipants()));
        return TraCuuDonResponse.builder()
                .loaiDon("TOUR")
                .bookingCode(dt.getBookingCode())
                .status(dt.getStatus())
                .tenDichVu(lich.getTour().getName())
                .ngayBatDau(lich.getDepartureDate())
                .gioKhoiHanh(lich.getDepartureTime())
                .soKhach(dt.getNumParticipants())
                .tongTien(total)
                .daThanhToan(paid ? total : BigDecimal.ZERO)
                .contactNameMasked(maskName(dt.getContactName()))
                .contactPhoneMasked(maskPhone(dt.getContactPhone()))
                .paymentCode(dt.getStatus() == BookingStatus.PENDING
                        ? thanhToanRepository.findFirstByDatTour_IdAndStatusOrderByCreatedAtDesc(dt.getId(), PaymentStatus.INITIATED)
                                .map(ThanhToan::getPaymentCode).orElse(null)
                        : null)
                .build();
    }

    /** Chống IDOR: chủ đơn hoặc lễ tân / quản lý / admin. Đơn không có tài khoản chỉ nhân viên mở lại được. */
    private static void assertOwnerOrStaff(NguoiDung owner) {
        if (SecurityUtils.hasAnyRole(STAFF_ROLES)) return;
        String uid = SecurityUtils.currentUserId().orElse(null);
        if (uid == null || owner == null || !uid.equals(owner.getId())) {
            throw new CommonException(HttpStatus.FORBIDDEN, "Bạn không có quyền thanh toán đơn này");
        }
    }

    private static void assertChoThanhToan(BookingStatus status) {
        if (status != BookingStatus.PENDING) {
            throw new CommonException("Đơn không ở trạng thái chờ thanh toán");
        }
    }

    private static String normalizeCode(String code) {
        return code == null ? "" : code.trim().toUpperCase(Locale.ROOT);
    }

    private static BigDecimal parseAmount(String value) {
        try {
            return value == null ? BigDecimal.ZERO : new BigDecimal(value.trim());
        } catch (NumberFormatException e) {
            return BigDecimal.ZERO;
        }
    }

    /** "Nguyễn Gia Hân" -> "N***** G** H**" */
    static String maskName(String name) {
        if (name == null || name.isBlank()) return null;
        return Arrays.stream(name.trim().split("\\s+"))
                .map(w -> w.charAt(0) + "*".repeat(Math.max(1, w.length() - 1)))
                .collect(Collectors.joining(" "));
    }

    /** "0912000001" -> "09******01" */
    static String maskPhone(String phone) {
        if (phone == null || phone.length() < 5) return null;
        return phone.substring(0, 2) + "*".repeat(phone.length() - 4) + phone.substring(phone.length() - 2);
    }
}
