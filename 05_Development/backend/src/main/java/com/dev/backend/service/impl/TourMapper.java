package com.dev.backend.service.impl;

import com.dev.backend.constant.enums.AttendanceOverdueReason;
import com.dev.backend.constant.enums.BookingStatus;
import com.dev.backend.constant.enums.DepartureStatus;
import com.dev.backend.dto.response.DatTourResponse;
import com.dev.backend.dto.response.KhachThamGiaTourResponse;
import com.dev.backend.dto.response.LichKhoiHanhResponse;
import com.dev.backend.dto.response.TourResponse;
import com.dev.backend.entity.*;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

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
    /** UC17 (BR17-12): danh sách điểm danh tự đóng sau giờ khởi hành 30 phút. */
    public static final int ATTENDANCE_GRACE_MINUTES = 30;
    /** Lịch chưa nhập giờ khởi hành: hạn điểm danh là cuối ngày khởi hành. */
    private static final LocalTime END_OF_DAY = LocalTime.of(23, 59, 59);
    /** UC17: đơn nằm ngoài danh sách đoàn khách — danh sách điểm danh chỉ gồm CONFIRMED / COMPLETED / NO_SHOW. */
    private static final List<BookingStatus> MANIFEST_EXCLUDED_STATUSES = List.of(
            BookingStatus.PENDING, BookingStatus.CANCELLED);

    @org.springframework.beans.factory.annotation.Autowired
    private com.dev.backend.repository.DatPhongRepository datPhongRepository;

    @org.springframework.beans.factory.annotation.Autowired
    private com.dev.backend.repository.DatTourRepository datTourRepository;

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
        boolean quaHan = isAttendanceOverdue(l, LocalDateTime.now(VN_ZONE));
        // UC17: chỉ đếm danh sách điểm danh khi chuyến thực sự quá hạn — tránh query thừa cho lịch bình thường
        Map<BookingStatus, Integer> soDon = quaHan ? demDonTheoTrangThai(l.getId()) : null;
        return LichKhoiHanhResponse.builder()
                .id(l.getId())
                .tourName(l.getTour() != null ? l.getTour().getName() : null)
                .tourId(l.getTour() != null ? l.getTour().getId() : null)
                .tourCode(l.getTour() != null ? l.getTour().getCode() : null)
                .departureDate(l.getDepartureDate())
                .departureTime(l.getDepartureTime())
                .capacity(l.getCapacity())
                .bookedSeats(l.getBookedSeats())
                .availableSlots(l.getCapacity() - l.getBookedSeats())
                .status(l.getStatus())
                .guideName(l.getGuide() != null ? l.getGuide().getFullName() : null)   // BR-LEGAL-17
                .guideId(l.getGuide() != null ? l.getGuide().getId() : null)
                .actualDepartureAt(l.getActualDepartureAt())      // UC17
                .actualCompletionAt(l.getActualCompletionAt())    // UC17
                .attendanceDeadline(attendanceDeadline(l))        // UC17 (BR17-12)
                .attendanceOverdue(quaHan)
                .attendanceOverdueReason(soDon == null ? null : overdueReason(soDon))  // UC17 (BR17-13)
                .attendanceTotal(soDon == null ? null : tong(soDon))
                .attendancePresent(soDon == null ? null : soDon.getOrDefault(BookingStatus.COMPLETED, 0))
                .attendanceAbsent(soDon == null ? null : soDon.getOrDefault(BookingStatus.NO_SHOW, 0))
                .attendancePending(soDon == null ? null : soDon.getOrDefault(BookingStatus.CONFIRMED, 0))
                .build();
    }

    /** UC17: số đơn trong danh sách điểm danh của 1 lịch khởi hành, nhóm theo trạng thái. */
    private Map<BookingStatus, Integer> demDonTheoTrangThai(String lichId) {
        Map<BookingStatus, Integer> ketqua = new EnumMap<>(BookingStatus.class);
        for (Object[] dong : datTourRepository.countByStatusForLich(lichId, MANIFEST_EXCLUDED_STATUSES)) {
            ketqua.put((BookingStatus) dong[0], ((Number) dong[1]).intValue());
        }
        return ketqua;
    }

    private static int tong(Map<BookingStatus, Integer> soDon) {
        return soDon.values().stream().mapToInt(Integer::intValue).sum();
    }

    /**
     * UC17 (BR17-13): phân loại lý do chuyến quá hạn điểm danh để giao diện báo đúng tình huống.
     *
     * <ul>
     *   <li>{@code AUTO_CLOSING} — có khách Có mặt, job sẽ tự đóng danh sách và chuyển "Đã khởi hành";</li>
     *   <li>{@code NO_BOOKING} — danh sách điểm danh trống (chuyến không có khách);</li>
     *   <li>{@code NOT_CHECKED_IN} — còn đơn chưa điểm danh và không có đơn nào Có mặt;</li>
     *   <li>{@code ALL_ABSENT} — đã điểm danh hết nhưng tất cả đều Vắng mặt.</li>
     * </ul>
     */
    public static AttendanceOverdueReason overdueReason(Map<BookingStatus, Integer> soDon) {
        if (soDon.getOrDefault(BookingStatus.COMPLETED, 0) > 0) {
            return AttendanceOverdueReason.AUTO_CLOSING;
        }
        if (tong(soDon) == 0) {
            return AttendanceOverdueReason.NO_BOOKING;
        }
        return soDon.getOrDefault(BookingStatus.CONFIRMED, 0) > 0
                ? AttendanceOverdueReason.NOT_CHECKED_IN
                : AttendanceOverdueReason.ALL_ABSENT;
    }

    // ── UC17: quy tắc điểm danh dùng chung cho service và job ─────────────

    /**
     * Danh sách điểm danh còn mở: chuyến SCHEDULED / FULL.
     * Tương thích dữ liệu cũ: chuyến DEPARTED nhưng chưa có actual_departure_at (do job tự động chuyển trạng thái
     * trước đây) vẫn coi là chưa đóng danh sách.
     */
    public static boolean isAttendanceOpen(LichKhoiHanhTour l) {
        DepartureStatus st = l.getStatus();
        return st == DepartureStatus.SCHEDULED || st == DepartureStatus.FULL
                || (st == DepartureStatus.DEPARTED && l.getActualDepartureAt() == null);
    }

    /** BR17-12: hạn chót điểm danh = ngày giờ khởi hành + 30 phút; lịch chưa có giờ khởi hành → 23:59:59 ngày khởi hành. */
    public static LocalDateTime attendanceDeadline(LichKhoiHanhTour l) {
        if (l.getDepartureDate() == null) {
            return null;
        }
        return l.getDepartureTime() != null
                ? l.getDepartureDate().atTime(l.getDepartureTime()).plusMinutes(ATTENDANCE_GRACE_MINUTES)
                : l.getDepartureDate().atTime(END_OF_DAY);
    }

    /** Đã quá hạn điểm danh mà danh sách vẫn chưa đóng. */
    public static boolean isAttendanceOverdue(LichKhoiHanhTour l, LocalDateTime now) {
        LocalDateTime deadline = attendanceDeadline(l);
        return deadline != null && isAttendanceOpen(l) && now.isAfter(deadline);
    }

    public DatTourResponse toDatTourResponse(DatTour dt) {
        LichKhoiHanhTour lich = dt.getLichKhoiHanh();
        Tour tour = lich.getTour();
        DatPhong datPhong = dt.getDatPhong();
        NguoiDung customer = dt.getNguoiDung();
        BigDecimal total = dt.getTotalAmount() != null
                ? dt.getTotalAmount()
                : dt.getUnitPrice().multiply(BigDecimal.valueOf(dt.getNumParticipants()));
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
                .itinerary(tour.getItinerary())                   // UC16: gửi kèm email xác nhận
                .durationHours(tour.getDurationHours())
                .meetingPoint(tour.getMeetingPoint())
                .lichKhoiHanhId(lich.getId())
                .departureDate(lich.getDepartureDate())
                .departureTime(lich.getDepartureTime())
                .guideName(lich.getGuide() != null ? lich.getGuide().getFullName() : null)   // BR-LEGAL-17
                .guidePhone(lich.getGuide() != null ? lich.getGuide().getPhone() : null)
                .guideEmail(lich.getGuide() != null ? lich.getGuide().getEmail() : null)
                .departureStatus(lich.getStatus())                // UC17
                .numParticipants(dt.getNumParticipants())
                .participants(dt.getParticipants().stream()
                        .map(p -> KhachThamGiaTourResponse.builder()
                                .id(p.getId())
                                .sortOrder(p.getSortOrder())
                                .fullName(p.getFullName())
                                .phone(p.getPhone())
                                .dateOfBirth(p.getDateOfBirth())
                                .isBooker(p.getIsBooker())
                                .attendanceStatus(p.getAttendanceStatus())
                                .build())
                        .toList())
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
                .attendanceNote(dt.getAttendanceNote())           // UC17
                .status(dt.getStatus())
                .createdAt(dt.getCreatedAt())
                .cancelledAt(dt.getCancelledAt())
                .build();
    }

    /** Lịch còn nhận đặt: khởi hành sau thời điểm hiện tại + 2 giờ (BR-BIZ-32). */
    public boolean isBookable(LichKhoiHanhTour lich) {
        LocalTime time = lich.getDepartureTime() != null ? lich.getDepartureTime() : LocalTime.MIN;
        return lich.getDepartureDate().atTime(time)
                .isAfter(LocalDateTime.now(VN_ZONE).plusHours(MIN_HOURS_BEFORE_DEPARTURE));
    }

}
