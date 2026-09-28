package com.dev.backend.service.impl;

import com.dev.backend.constant.enums.BookingStatus;
import com.dev.backend.dto.response.DatTourResponse;
import com.dev.backend.dto.response.LichKhoiHanhResponse;
import com.dev.backend.dto.response.TourResponse;
import com.dev.backend.entity.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.Arrays;
import java.util.Base64;
import java.util.List;

/**
 * Chuyển entity Tour / LichKhoiHanhTour / DatTour → DTO, dùng chung cho
 * API khách (UC15, UC16) và API quản trị tour (UC04).
 * Gọi bên trong transaction vì có truy cập quan hệ LAZY.
 */
@Component
public class TourMapper {

    static final ZoneId VN_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
    /** BR-BIZ-32: không nhận đặt tour khởi hành trong vòng 2 giờ tới. */
    static final int MIN_HOURS_BEFORE_DEPARTURE = 2;

    /** Khóa ký QR vé tour (BR-BIZ-33) — dùng chung secret của hệ thống. */
    @Value("${app.jwt.secret}")
    private String qrSigningSecret;

    @org.springframework.beans.factory.annotation.Autowired
    private com.dev.backend.repository.DatPhongRepository datPhongRepository;

    public TourResponse toTourResponse(Tour tour, List<LichKhoiHanhTour> departures) {
        return TourResponse.builder()
                .id(tour.getId())
                .code(tour.getCode())
                .name(tour.getName())
                .description(tour.getDescription())
                .itinerary(tour.getItinerary())
                .durationHours(tour.getDurationHours())
                .pricePerPerson(tour.getPricePerPerson())
                .minParticipants(tour.getMinParticipants())
                .meetingPoint(tour.getMeetingPoint())
                .latitude(tour.getLatitude())
                .longitude(tour.getLongitude())
                .safetyWarning(tour.getSafetyWarning())     // BR-LEGAL-16
                .insuranceInfo(tour.getInsuranceInfo())     // BR-LEGAL-16
                .refundPolicy(tour.getRefundPolicy())       // BR-LEGAL-18
                .isActive(tour.getIsActive())
                .images(tour.getImages().stream().map(AnhTour::getImageUrl).toList())
                .departures(departures.stream().map(this::toLichKhoiHanhResponse).toList())
                .createdAt(tour.getCreatedAt())
                .updatedAt(tour.getUpdatedAt())
                .build();
    }

    public LichKhoiHanhResponse toLichKhoiHanhResponse(LichKhoiHanhTour l) {
        return LichKhoiHanhResponse.builder()
                .id(l.getId())
                .tourName(l.getTour() != null ? l.getTour().getName() : null)
                .departureDate(l.getDepartureDate())
                .departureTime(l.getDepartureTime())
                .capacity(l.getCapacity())
                .bookedSeats(l.getBookedSeats())
                .availableSlots(l.getCapacity() - l.getBookedSeats())
                .status(l.getStatus())
                .guideName(l.getGuide() != null ? l.getGuide().getFullName() : null)   // BR-LEGAL-17
                .guideId(l.getGuide() != null ? l.getGuide().getId() : null)
                .build();
    }

    public DatTourResponse toDatTourResponse(DatTour dt) {
        LichKhoiHanhTour lich = dt.getLichKhoiHanh();
        Tour tour = lich.getTour();
        DatPhong datPhong = dt.getDatPhong();
        NguoiDung customer = dt.getNguoiDung();
        BigDecimal total = dt.getTotalAmount() != null
                ? dt.getTotalAmount()
                : dt.getUnitPrice().multiply(BigDecimal.valueOf(dt.getNumParticipants()));
        boolean hasTicket = dt.getStatus() == BookingStatus.CONFIRMED || dt.getStatus() == BookingStatus.COMPLETED;

        String roomNumber = null;
        if (datPhong != null) {
            roomNumber = datPhongRepository.findModule3RoomNumberByBookingId(datPhong.getId()).orElse(null);
        }

        return DatTourResponse.builder()
                .id(dt.getId())
                .bookingCode(dt.getBookingCode())
                .tourId(tour.getId())
                .tourName(tour.getName())
                .tourCode(tour.getCode())
                .meetingPoint(tour.getMeetingPoint())
                .lichKhoiHanhId(lich.getId())
                .departureDate(lich.getDepartureDate())
                .departureTime(lich.getDepartureTime())
                .guideName(lich.getGuide() != null ? lich.getGuide().getFullName() : null)
                .numParticipants(dt.getNumParticipants())
                .unitPrice(dt.getUnitPrice())
                .totalAmount(total)
                .chargeToRoom(dt.getChargeToRoom())
                .datPhongId(datPhong != null ? datPhong.getId() : null)
                .datPhongBookingCode(datPhong != null ? datPhong.getBookingCode() : null)
                .customerId(customer != null ? customer.getId() : null)
                .customerName(customer != null ? customer.getFullName() : null)
                .customerEmail(customer != null ? customer.getEmail() : null)
                .customerPhone(customer != null ? customer.getPhone() : null)
                .contactName(dt.getContactName())
                .contactEmail(dt.getContactEmail())
                .contactPhone(dt.getContactPhone())
                .roomNumber(roomNumber)
                .specialRequests(dt.getSpecialRequests())
                .insuranceInfo(tour.getInsuranceInfo())
                .status(dt.getStatus())
                .qrTicketCode(hasTicket ? dt.getQrTicketCode() : null)
                .qrPayload(hasTicket && dt.getQrTicketCode() != null ? buildQrPayload(dt) : null)
                .createdAt(dt.getCreatedAt())
                .cancelledAt(dt.getCancelledAt())
                .build();
    }

    /** Nội dung QR: PNTOUR|TourBookingID|TourDate|ParticipantCount|Signature (BR-BIZ-33). */
    public String buildQrPayload(DatTour dt) {
        String data = dt.getId() + "|" + dt.getLichKhoiHanh().getDepartureDate() + "|" + dt.getNumParticipants();
        return "PNTOUR|" + data + "|" + sign(data + "|" + dt.getQrTicketCode());
    }

    /** Lịch còn nhận đặt: khởi hành sau thời điểm hiện tại + 2 giờ (BR-BIZ-32). */
    public boolean isBookable(LichKhoiHanhTour lich) {
        LocalTime time = lich.getDepartureTime() != null ? lich.getDepartureTime() : LocalTime.MIN;
        return lich.getDepartureDate().atTime(time)
                .isAfter(LocalDateTime.now(VN_ZONE).plusHours(MIN_HOURS_BEFORE_DEPARTURE));
    }

    private String sign(String data) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(qrSigningSecret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            byte[] digest = mac.doFinal(data.getBytes(StandardCharsets.UTF_8));
            return Base64.getUrlEncoder().withoutPadding().encodeToString(Arrays.copyOf(digest, 16));
        } catch (Exception ex) {
            throw new IllegalStateException("Không thể ký mã QR vé tour", ex);
        }
    }
}
