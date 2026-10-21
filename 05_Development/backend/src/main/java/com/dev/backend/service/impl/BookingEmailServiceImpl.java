package com.dev.backend.service.impl;

import com.dev.backend.entity.BanAn;
import com.dev.backend.entity.ChiTietDatPhong;
import com.dev.backend.entity.DatBan;
import com.dev.backend.entity.DatPhong;
import com.dev.backend.entity.DatTour;
import com.dev.backend.entity.HangPhong;
import com.dev.backend.entity.LichKhoiHanhTour;
import com.dev.backend.entity.NguoiDung;
import com.dev.backend.entity.Tour;
import com.dev.backend.service.BookingEmailService;
import com.dev.backend.service.EmailService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.math.BigDecimal;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.Locale;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class BookingEmailServiceImpl implements BookingEmailService {

    private static final String SUBJECT_PREFIX = "[PhucNguyen Resort] ";
    /** Email đã ẩn danh hóa (UC05) — không phải hộp thư thật. */
    private static final String ANONYMIZED_DOMAIN = "@anonymized.local";
    private static final Locale VI = Locale.forLanguageTag("vi-VN");
    private static final DateTimeFormatter VN_DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final DateTimeFormatter VN_TIME = DateTimeFormatter.ofPattern("HH:mm");
    private static final String FOOTER = "\nCảm ơn bạn đã lựa chọn PhucNguyen Resort!\n"
            + "Đây là email tự động, vui lòng không trả lời email này.";

    private final EmailService emailService;

    @Override
    public void guiEmailDatPhongThanhCong(DatPhong datPhong) {
        String to = StringUtils.defaultIfBlank(datPhong.getContactEmail(), emailOf(datPhong.getNguoiDung()));
        String hangPhong = datPhong.getDetails().stream()
                .map(ChiTietDatPhong::getHangPhong)
                .filter(Objects::nonNull)
                .map(HangPhong::getName)
                .distinct()
                .collect(Collectors.joining(", "));
        long soDem = ChronoUnit.DAYS.between(datPhong.getCheckInDate(), datPhong.getCheckOutDate());

        String body = "Xin chào " + displayName(datPhong.getContactName(), datPhong.getNguoiDung()) + ",\n\n"
                + "Đơn đặt phòng của bạn đã được xác nhận thành công. Thông tin đặt phòng:\n\n"
                + "- Mã đặt phòng: " + datPhong.getBookingCode() + "\n"
                + (hangPhong.isEmpty() ? "" : "- Hạng phòng: " + hangPhong + "\n")
                + "- Nhận phòng: " + datPhong.getCheckInDate().format(VN_DATE) + "\n"
                + "- Trả phòng: " + datPhong.getCheckOutDate().format(VN_DATE) + " (" + soDem + " đêm)\n"
                + "- Số khách: " + datPhong.getNumAdults() + " người lớn"
                + (datPhong.getNumChildren() != null && datPhong.getNumChildren() > 0
                        ? ", " + datPhong.getNumChildren() + " trẻ em" : "") + "\n"
                + "- Tổng tiền: " + formatMoney(datPhong.getEstimatedTotal()) + "\n"
                + "- Đã thanh toán: " + formatMoney(datPhong.getDepositAmount()) + "\n"
                + (StringUtils.isBlank(datPhong.getSpecialRequest()) ? ""
                        : "- Yêu cầu đặc biệt: " + datPhong.getSpecialRequest() + "\n")
                + "\nVui lòng mang theo CCCD/Hộ chiếu và xuất trình mã đặt phòng khi làm thủ tục nhận phòng.\n"
                + FOOTER;
        sendAfterCommit(to, SUBJECT_PREFIX + "Đặt phòng thành công - " + datPhong.getBookingCode(), body);
    }

    @Override
    public void guiEmailDatBanThanhCong(DatBan datBan) {
        BanAn banAn = datBan.getBanAn();
        String khuVuc = banAn != null && StringUtils.isNotBlank(banAn.getZone()) ? banAn.getZone() : datBan.getPreferredZone();

        String body = "Xin chào " + displayName(datBan.getContactName(), datBan.getNguoiDung()) + ",\n\n"
                + "Yêu cầu đặt bàn của bạn đã được nhà hàng xác nhận thành công. Thông tin đặt bàn:\n\n"
                + "- Ngày: " + datBan.getReservationDate().format(VN_DATE) + "\n"
                + "- Giờ: " + datBan.getSlotStart().format(VN_TIME)
                + (datBan.getSlotEnd() != null ? " - " + datBan.getSlotEnd().format(VN_TIME) : "") + "\n"
                + "- Số khách: " + datBan.getPartySize() + "\n"
                + (banAn != null ? "- Bàn số: " + banAn.getTableNumber() + "\n" : "")
                + (StringUtils.isBlank(khuVuc) ? "" : "- Khu vực: " + khuVuc + "\n")
                + (StringUtils.isBlank(datBan.getNote()) ? "" : "- Ghi chú: " + datBan.getNote() + "\n")
                + "\nNhà hàng giữ bàn tối đa 30 phút kể từ giờ đặt. Vui lòng đến đúng giờ.\n"
                + FOOTER;
        String to = StringUtils.defaultIfBlank(datBan.getContactEmail(), emailOf(datBan.getNguoiDung()));
        sendAfterCommit(to, SUBJECT_PREFIX + "Đặt bàn thành công", body);
    }

    @Override
    public void guiEmailDatTourThanhCong(DatTour datTour) {
        LichKhoiHanhTour lich = datTour.getLichKhoiHanh();
        Tour tour = lich.getTour();
        BigDecimal tongTien = datTour.getUnitPrice().multiply(BigDecimal.valueOf(datTour.getNumParticipants()));

        String body = "Xin chào " + displayName(datTour.getContactName(), datTour.getNguoiDung()) + ",\n\n"
                + "Đơn đặt tour của bạn đã được xác nhận thành công. Thông tin đặt tour:\n\n"
                + "- Mã đặt tour: " + datTour.getBookingCode() + "\n"
                + "- Tour: " + tour.getName() + "\n"
                + "- Ngày khởi hành: " + lich.getDepartureDate().format(VN_DATE)
                + (lich.getDepartureTime() != null ? " lúc " + lich.getDepartureTime().format(VN_TIME) : "") + "\n"
                + (StringUtils.isBlank(tour.getMeetingPoint()) ? "" : "- Điểm tập trung: " + tour.getMeetingPoint() + "\n")
                + "- Số người tham gia: " + datTour.getNumParticipants() + "\n"
                + "- Tổng tiền: " + formatMoney(tongTien)
                + (Boolean.TRUE.equals(datTour.getChargeToRoom()) ? " (ghi vào hóa đơn phòng, thanh toán khi trả phòng)" : "")
                + "\n"
                + (StringUtils.isBlank(tour.getItinerary()) ? "" : "\nLịch trình:\n" + tour.getItinerary() + "\n")
                + "\nVui lòng có mặt tại điểm tập trung trước giờ khởi hành 15 phút.\n"
                + FOOTER;
        sendAfterCommit(datTour.getContactEmail(),
                SUBJECT_PREFIX + "Đặt tour thành công - " + datTour.getBookingCode(), body);
    }

    /**
     * Chỉ gửi khi transaction commit (đơn rollback thì không báo "thành công"), gửi bất đồng bộ để
     * request / webhook SePay không phải chờ SMTP; lỗi gửi chỉ ghi log (EF01-C).
     */
    private void sendAfterCommit(String to, String subject, String body) {
        if (StringUtils.isBlank(to) || to.toLowerCase(Locale.ROOT).endsWith(ANONYMIZED_DOMAIN)) {
            log.warn("Bỏ qua email '{}' vì đơn không có email liên hệ hợp lệ", subject);
            return;
        }
        Runnable task = () -> CompletableFuture.runAsync(() -> {
            try {
                emailService.send(to, subject, body);
            } catch (RuntimeException ex) {
                log.error("Gửi email xác nhận đặt chỗ thất bại (subject={}): {}", subject, ex.getMessage());
            }
        });
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    task.run();
                }
            });
        } else {
            task.run();
        }
    }

    private static String emailOf(NguoiDung nguoiDung) {
        return nguoiDung != null ? nguoiDung.getEmail() : null;
    }

    private static String displayName(String contactName, NguoiDung nguoiDung) {
        if (StringUtils.isNotBlank(contactName)) return contactName;
        if (nguoiDung != null && StringUtils.isNotBlank(nguoiDung.getFullName())) return nguoiDung.getFullName();
        return "Quý khách";
    }

    private static String formatMoney(BigDecimal amount) {
        return String.format(VI, "%,.0f VNĐ", amount != null ? amount : BigDecimal.ZERO);
    }
}
