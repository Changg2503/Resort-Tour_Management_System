package com.dev.backend.service.impl;

import com.dev.backend.constant.enums.BookingStatus;
import com.dev.backend.constant.enums.DepartureStatus;
import com.dev.backend.constant.enums.UserStatus;
import com.dev.backend.dto.request.LichKhoiHanhRequest;
import com.dev.backend.dto.request.TourRequest;
import com.dev.backend.dto.response.BaseResponsePaging;
import com.dev.backend.dto.response.DatTourResponse;
import com.dev.backend.dto.response.HuongDanVienResponse;
import com.dev.backend.dto.response.LichKhoiHanhResponse;
import com.dev.backend.dto.response.TourResponse;
import com.dev.backend.entity.AnhTour;
import com.dev.backend.entity.DatTour;
import com.dev.backend.entity.LichKhoiHanhTour;
import com.dev.backend.entity.NguoiDung;
import com.dev.backend.entity.Tour;
import com.dev.backend.exception.customize.CommonException;
import com.dev.backend.repository.DatTourRepository;
import com.dev.backend.repository.LichKhoiHanhTourRepository;
import com.dev.backend.repository.NguoiDungRepository;
import com.dev.backend.repository.TourRepository;
import com.dev.backend.service.AdminTourService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.Objects;

@Slf4j
@Service
@RequiredArgsConstructor
public class AdminTourServiceImpl implements AdminTourService {

    private static final int MAX_PAGE_SIZE = 100;
    private static final String GUIDE_ROLE = "TOUR_GUIDE";
    /** Booking còn hiệu lực — chặn xóa / hủy lịch, giảm sức chứa. */
    private static final List<BookingStatus> ACTIVE_BOOKING = List.of(BookingStatus.PENDING, BookingStatus.CONFIRMED);

    private final TourRepository tourRepository;
    private final LichKhoiHanhTourRepository lichKhoiHanhRepository;
    private final DatTourRepository datTourRepository;
    private final NguoiDungRepository nguoiDungRepository;
    private final TourMapper tourMapper;

    // ─────────────────────────────────────────────────────────────────────
    // Tour
    // ─────────────────────────────────────────────────────────────────────

    @Override
    @Transactional(readOnly = true)
    public BaseResponsePaging<TourResponse> getDanhSachTour(String keyword, Boolean active, int page, int size) {
        int safePage = Math.max(page, 0);
        int safeSize = Math.min(Math.max(size, 1), MAX_PAGE_SIZE);
        Page<Tour> result = tourRepository.adminSearch(blankToNull(keyword), active, PageRequest.of(safePage, safeSize));
        return BaseResponsePaging.<TourResponse>builder()
                .data(result.getContent().stream().map(this::toAdminTourResponse).toList())
                .page(safePage)
                .size(safeSize)
                .total(result.getTotalElements())
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public TourResponse getChiTietTour(String id) {
        return toAdminTourResponse(findTour(id));
    }

    @Override
    @Transactional
    public TourResponse taoTour(TourRequest request) {
        String code = request.getCode().trim().toUpperCase();
        if (tourRepository.existsByCodeIgnoreCase(code)) {
            throw error(HttpStatus.CONFLICT, "Mã tour đã tồn tại: " + code);
        }
        Tour tour = Tour.builder().code(code).build();
        applyRequest(tour, request);
        tourRepository.save(tour);
        log.info("Admin tạo tour {}", code);
        return toAdminTourResponse(tour);
    }

    @Override
    @Transactional
    public TourResponse capNhatTour(String id, TourRequest request) {
        Tour tour = findTour(id);
        String code = request.getCode().trim().toUpperCase();
        if (tourRepository.existsByCodeIgnoreCaseAndIdNot(code, id)) {
            throw error(HttpStatus.CONFLICT, "Mã tour đã tồn tại: " + code);
        }
        tour.setCode(code);
        applyRequest(tour, request);
        tourRepository.save(tour);
        return toAdminTourResponse(tour);
    }

    @Override
    @Transactional
    public TourResponse capNhatTrangThaiBan(String id, boolean active) {
        Tour tour = findTour(id);
        if (active) {
            requireSellable(tour);
        }
        tour.setIsActive(active);
        tourRepository.save(tour);
        return toAdminTourResponse(tour);
    }

    @Override
    @Transactional
    public void xoaTour(String id) {
        Tour tour = findTour(id);
        // BR-BIZ-09: không xóa tour đang có booking; đã có lịch sử booking thì chỉ ngừng bán để giữ dữ liệu hóa đơn
        if (datTourRepository.existsByLichKhoiHanh_Tour_IdAndStatusIn(id, ACTIVE_BOOKING)) {
            throw error(HttpStatus.CONFLICT, "Không thể xóa tour đang có booking PENDING/CONFIRMED");
        }
        if (datTourRepository.existsByLichKhoiHanh_Tour_Id(id)) {
            throw error(HttpStatus.CONFLICT,
                    "Tour đã có lịch sử đặt chỗ nên không thể xóa. Hãy chuyển sang \"Ngừng bán\".");
        }
        lichKhoiHanhRepository.deleteAll(lichKhoiHanhRepository.findAllByTourForAdmin(id));
        tourRepository.delete(tour);
        log.info("Admin xóa tour {}", tour.getCode());
    }

    // ─────────────────────────────────────────────────────────────────────
    // Lịch khởi hành
    // ─────────────────────────────────────────────────────────────────────

    @Override
    @Transactional
    public LichKhoiHanhResponse taoLichKhoiHanh(String tourId, LichKhoiHanhRequest request) {
        Tour tour = findTour(tourId);
        ensureDepartureInFuture(request.getDepartureDate(), request.getDepartureTime());
        if (lichKhoiHanhRepository.existsByTour_IdAndDepartureDateAndDepartureTime(
                tourId, request.getDepartureDate(), request.getDepartureTime())) {
            throw error(HttpStatus.CONFLICT, "Tour đã có lịch khởi hành vào ngày giờ này");
        }
        LichKhoiHanhTour lich = LichKhoiHanhTour.builder()
                .tour(tour)
                .departureDate(request.getDepartureDate())
                .departureTime(request.getDepartureTime())
                .capacity(request.getCapacity())
                .bookedSeats(0)
                .guide(resolveGuide(request.getGuideId()))
                .status(DepartureStatus.SCHEDULED)
                .build();
        lichKhoiHanhRepository.save(lich);
        return tourMapper.toLichKhoiHanhResponse(lich);
    }

    @Override
    @Transactional
    public LichKhoiHanhResponse capNhatLichKhoiHanh(String lichId, LichKhoiHanhRequest request) {
        LichKhoiHanhTour lich = lichKhoiHanhRepository.findByIdForUpdate(lichId)
                .orElseThrow(() -> error(HttpStatus.NOT_FOUND, "Lịch khởi hành không tồn tại"));
        boolean hasBookings = datTourRepository.existsByLichKhoiHanh_IdAndStatusIn(lichId, ACTIVE_BOOKING);

        // Đổi ngày giờ khi đã có khách sẽ làm sai vé QR đã gửi
        boolean scheduleChanged = !request.getDepartureDate().equals(lich.getDepartureDate())
                || !Objects.equals(request.getDepartureTime(), lich.getDepartureTime());

        // UC17 (BR17-5): "Đã khởi hành" / "Đã hoàn thành" do Hướng dẫn viên cập nhật qua điểm danh;
        // Quản trị viên chỉ xem, không tự chuyển sang hoặc đổi khỏi 2 trạng thái này.
        // Chuyến DEPARTED cũ chưa có giờ khởi hành thực tế (do job tự động cũ) chưa thật sự được HDV khởi hành:
        // vẫn cho Quản trị viên hủy khi quá hạn điểm danh mà không có khách Có mặt (BR17-13).
        boolean daKhoiHanh = (lich.getStatus() == DepartureStatus.DEPARTED && lich.getActualDepartureAt() != null)
                || lich.getStatus() == DepartureStatus.COMPLETED;
        boolean doiTrangThai = request.getStatus() != null && request.getStatus() != lich.getStatus();
        if (daKhoiHanh) {
            if (request.getStatus() != null && request.getStatus() != lich.getStatus()) {
                throw error(HttpStatus.CONFLICT,
                        "Chuyến đi đã khởi hành/hoàn thành — trạng thái do Hướng dẫn viên cập nhật, không thể thay đổi.");
            }
            if (scheduleChanged) {
                throw error(HttpStatus.CONFLICT, "Chuyến đi đã khởi hành/hoàn thành, không thể đổi ngày/giờ khởi hành");
            }
        } else if (doiTrangThai
                && (request.getStatus() == DepartureStatus.DEPARTED || request.getStatus() == DepartureStatus.COMPLETED)) {
            throw error(HttpStatus.BAD_REQUEST,
                    "Trạng thái \"Đã khởi hành\" / \"Đã hoàn thành\" do Hướng dẫn viên cập nhật khi đóng danh sách điểm danh và kết thúc tour.");
        }

        if (scheduleChanged) {
            if (hasBookings) {
                throw error(HttpStatus.CONFLICT, "Lịch đã có khách đặt, không thể đổi ngày/giờ khởi hành");
            }
            ensureDepartureInFuture(request.getDepartureDate(), request.getDepartureTime());
            if (lichKhoiHanhRepository.existsByTour_IdAndDepartureDateAndDepartureTime(
                    lich.getTour().getId(), request.getDepartureDate(), request.getDepartureTime())) {
                throw error(HttpStatus.CONFLICT, "Tour đã có lịch khởi hành vào ngày giờ này");
            }
        }
        // BR-LEGAL-19: sức chứa không được nhỏ hơn số chỗ đã bán
        if (request.getCapacity() < lich.getBookedSeats()) {
            throw error(HttpStatus.BAD_REQUEST,
                    "Sức chứa không được nhỏ hơn số chỗ đã đặt (" + lich.getBookedSeats() + ")");
        }

        DepartureStatus status = request.getStatus() != null ? request.getStatus() : lich.getStatus();
        if (status == DepartureStatus.CANCELLED && hasBookings) {
            throw error(HttpStatus.CONFLICT,
                    "Lịch còn booking PENDING/CONFIRMED — hãy hủy/hoàn tiền các booking trước khi hủy lịch");
        }
        // FULL do hệ thống tự tính theo số chỗ
        if (status == DepartureStatus.SCHEDULED || status == DepartureStatus.FULL) {
            status = lich.getBookedSeats() >= request.getCapacity() ? DepartureStatus.FULL : DepartureStatus.SCHEDULED;
        }

        lich.setDepartureDate(request.getDepartureDate());
        lich.setDepartureTime(request.getDepartureTime());
        lich.setCapacity(request.getCapacity());
        lich.setGuide(resolveGuide(request.getGuideId()));
        lich.setStatus(status);
        lichKhoiHanhRepository.save(lich);
        return tourMapper.toLichKhoiHanhResponse(lich);
    }

    @Override
    @Transactional
    public void xoaLichKhoiHanh(String lichId) {
        LichKhoiHanhTour lich = findLich(lichId);
        if (datTourRepository.existsByLichKhoiHanh_Id(lichId)) {
            throw error(HttpStatus.CONFLICT,
                    "Lịch đã có booking nên không thể xóa. Hãy chuyển trạng thái sang \"Đã hủy\".");
        }
        lichKhoiHanhRepository.delete(lich);
    }

    @Override
    @Transactional(readOnly = true)
    public List<HuongDanVienResponse> getDanhSachHuongDanVien() {
        return nguoiDungRepository.findByRoleCodeAndStatus(GUIDE_ROLE, UserStatus.ACTIVE).stream()
                .map(n -> HuongDanVienResponse.builder()
                        .id(n.getId())
                        .fullName(n.getFullName())
                        .email(n.getEmail())
                        .phone(n.getPhone())
                        .build())
                .toList();
    }

    // ─────────────────────────────────────────────────────────────────────
    // Khách đặt tour
    // ─────────────────────────────────────────────────────────────────────

    @Override
    @Transactional(readOnly = true)
    public BaseResponsePaging<DatTourResponse> getDanhSachKhachDatTour(
            String tourId, String lichId, BookingStatus status,
            LocalDate fromDate, LocalDate toDate, String keyword, int page, int size) {
        int safePage = Math.max(page, 0);
        int safeSize = Math.min(Math.max(size, 1), MAX_PAGE_SIZE);
        Page<DatTour> result = datTourRepository.adminSearch(
                blankToNull(tourId), blankToNull(lichId), status, fromDate, toDate, blankToNull(keyword),
                PageRequest.of(safePage, safeSize));
        return BaseResponsePaging.<DatTourResponse>builder()
                .data(result.getContent().stream().map(tourMapper::toDatTourResponse).toList())
                .page(safePage)
                .size(safeSize)
                .total(result.getTotalElements())
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public DatTourResponse getChiTietBooking(String id) {
        return datTourRepository.findById(id)
                .map(tourMapper::toDatTourResponse)
                .orElseThrow(() -> error(HttpStatus.NOT_FOUND, "Không tìm thấy booking tour"));
    }

    // ─────────────────────────────────────────────────────────────────────
    // Helpers
    // ─────────────────────────────────────────────────────────────────────

    private void applyRequest(Tour tour, TourRequest request) {
        tour.setName(request.getName().trim());
        tour.setDescription(blankToNull(request.getDescription()));
        tour.setItinerary(blankToNull(request.getItinerary()));
        tour.setDurationHours(request.getDurationHours());
        tour.setPricePerPerson(request.getPricePerPerson());
        tour.setMinParticipants(request.getMinParticipants());
        tour.setMeetingPoint(blankToNull(request.getMeetingPoint()));
        if ((request.getLatitude() == null) != (request.getLongitude() == null)) {
            throw error(HttpStatus.BAD_REQUEST, "Phải nhập đủ cả vĩ độ và kinh độ (hoặc bỏ trống cả hai)");
        }
        tour.setLatitude(request.getLatitude());
        tour.setLongitude(request.getLongitude());
        tour.setSafetyWarning(request.getSafetyWarning().trim());
        tour.setInsuranceInfo(request.getInsuranceInfo().trim());
        tour.setRefundPolicy(request.getRefundPolicy().trim());

        // Thay toàn bộ ảnh theo thứ tự gửi lên (orphanRemoval xóa ảnh cũ)
        tour.getImages().clear();
        List<String> urls = request.getImages() == null ? List.of() : request.getImages().stream()
                .map(String::trim).filter(u -> !u.isEmpty()).distinct().toList();
        for (int i = 0; i < urls.size(); i++) {
            tour.getImages().add(AnhTour.builder().tour(tour).imageUrl(urls.get(i)).sortOrder(i).build());
        }

        boolean active = !Boolean.FALSE.equals(request.getIsActive());
        if (active) {
            requireSellable(tour);
        }
        tour.setIsActive(active);
    }

    /** BR-LEGAL-16 + BR-BIZ-08: đủ 3 thông tin pháp lý và có ít nhất 1 ảnh mới được mở bán. */
    private void requireSellable(Tour tour) {
        if (isBlank(tour.getSafetyWarning()) || isBlank(tour.getInsuranceInfo()) || isBlank(tour.getRefundPolicy())) {
            throw error(HttpStatus.BAD_REQUEST,
                    "Tour phải có đủ Cảnh báo an toàn, Bảo hiểm và Chính sách hoàn tiền mới được mở bán");
        }
        if (tour.getImages().isEmpty()) {
            throw error(HttpStatus.BAD_REQUEST, "Tour phải có ít nhất 1 ảnh mới được mở bán");
        }
    }

    private NguoiDung resolveGuide(String guideId) {
        if (isBlank(guideId)) return null;
        NguoiDung guide = nguoiDungRepository.findById(guideId)
                .orElseThrow(() -> error(HttpStatus.NOT_FOUND, "Không tìm thấy hướng dẫn viên"));
        boolean isGuide = guide.getRoles().stream().anyMatch(r -> GUIDE_ROLE.equals(r.getCode()));
        if (!isGuide || guide.getStatus() != UserStatus.ACTIVE) {
            throw error(HttpStatus.BAD_REQUEST, "Tài khoản được chọn không phải hướng dẫn viên đang hoạt động");
        }
        return guide;
    }

    private TourResponse toAdminTourResponse(Tour tour) {
        TourResponse response = tourMapper.toTourResponse(
                tour, tour.getId() == null ? List.of() : lichKhoiHanhRepository.findAllByTourForAdmin(tour.getId()));
        response.setActiveBookings(tour.getId() == null ? 0L
                : datTourRepository.countByLichKhoiHanh_Tour_IdAndStatusIn(tour.getId(), ACTIVE_BOOKING));
        return response;
    }

    private Tour findTour(String id) {
        return tourRepository.findById(id)
                .orElseThrow(() -> error(HttpStatus.NOT_FOUND, "Tour không tồn tại"));
    }

    private LichKhoiHanhTour findLich(String id) {
        return lichKhoiHanhRepository.findById(id)
                .orElseThrow(() -> error(HttpStatus.NOT_FOUND, "Lịch khởi hành không tồn tại"));
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    private static String blankToNull(String value) {
        return isBlank(value) ? null : value.trim();
    }

    /**
     * UC04: thời điểm khởi hành của lịch mới (hoặc lịch vừa đổi ngày/giờ) phải ở tương lai theo giờ Việt Nam.
     *
     * <p>Kiểm tra cả ngày <b>và</b> giờ: 19:00 ngày 15/10 không thể tạo lịch khởi hành 08:00 cùng ngày 15/10.
     * Lịch chưa nhập giờ khởi hành chỉ kiểm tra theo ngày (giờ sẽ bổ sung sau).
     */
    private void ensureDepartureInFuture(LocalDate ngay, LocalTime gio) {
        LocalDateTime now = LocalDateTime.now(TourMapper.VN_ZONE);
        if (ngay.isBefore(now.toLocalDate())) {
            throw error(HttpStatus.BAD_REQUEST, "Không thể lưu lịch khởi hành, hãy chọn ngày từ hôm nay trở đi.");
        }
        if (gio != null && !ngay.atTime(gio).isAfter(now)) {
            throw error(HttpStatus.BAD_REQUEST, "Không thể lưu lịch khởi hành, hãy chọn giờ muộn hơn hoặc đổi sang ngày khác.");
        }
    }

    private static CommonException error(HttpStatus status, String message) {
        CommonException ex = new CommonException(message);
        ex.setHttpStatus(status);
        return ex;
    }
}
