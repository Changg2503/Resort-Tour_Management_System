package com.dev.backend.service.impl;

import com.dev.backend.constant.enums.ParticipantAttendance;
import com.dev.backend.constant.enums.AuditAction;
import com.dev.backend.constant.enums.BookingStatus;
import com.dev.backend.constant.enums.DepartureStatus;
import com.dev.backend.constant.enums.Direction;
import com.dev.backend.constant.enums.OpenClosedStatus;
import com.dev.backend.constant.enums.PaymentStatus;
import com.dev.backend.constant.enums.ReviewTargetType;
import com.dev.backend.constant.enums.SourceRefType;
import com.dev.backend.constant.enums.TransactionType;
import com.dev.backend.constant.enums.UserStatus;
import com.dev.backend.dto.request.DatTourRequest;
import com.dev.backend.dto.request.KhachThamGiaTourRequest;
import com.dev.backend.dto.request.TourSearchRequest;
import com.dev.backend.dto.response.BaseResponsePaging;
import com.dev.backend.dto.response.DatTourResponse;
import com.dev.backend.dto.response.FolioResponse;
import com.dev.backend.dto.response.PhongLuuTruResponse;
import com.dev.backend.dto.response.TourResponse;
import com.dev.backend.entity.*;
import com.dev.backend.exception.customize.CommonException;
import com.dev.backend.repository.*;
import com.dev.backend.security.SecurityUtils;
import com.dev.backend.service.AuditLogService;
import com.dev.backend.service.BookingEmailService;
import com.dev.backend.service.FolioService;
import com.dev.backend.service.TourService;
import com.dev.backend.util.JsonPayloadBuilder;
import com.dev.backend.service.payment.ThanhToanFactory;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.*;

@Slf4j
@Service
@RequiredArgsConstructor
public class TourServiceImpl implements TourService {

    private static final ZoneId VN_ZONE = TourMapper.VN_ZONE;
    private static final int MIN_HOURS_BEFORE_DEPARTURE = TourMapper.MIN_HOURS_BEFORE_DEPARTURE;
    private static final int MAX_PAGE_SIZE = 50;
    private static final List<BookingStatus> TOUR_STATUSES = List.of(
            BookingStatus.PENDING, BookingStatus.CONFIRMED, BookingStatus.COMPLETED,
            BookingStatus.CANCELLED, BookingStatus.NO_SHOW);
    /** Admin/Manager chỉ được xác nhận hoặc hủy — KHÔNG được đặt COMPLETED/NO_SHOW. */
    private static final List<BookingStatus> ADMIN_ALLOWED_STATUSES = List.of(
            BookingStatus.CONFIRMED, BookingStatus.CANCELLED);
    /** UC17: HDV điểm danh — Có mặt = COMPLETED, Vắng mặt = NO_SHOW. */
    private static final List<BookingStatus> HDV_ALLOWED_STATUSES = List.of(
            BookingStatus.COMPLETED, BookingStatus.NO_SHOW);
    private static final String[] BOOKING_STAFF_ROLES = {"RECEPTIONIST", "MANAGER", "ADMIN"};
    /** PAY-12: chống spam giữ chỗ khi cho khách không có tài khoản đặt. */
    private static final int MAX_PENDING_PER_CONTACT = 2;
    /** UC17: đơn hiển thị trên danh sách đoàn khách = CONFIRMED / COMPLETED / NO_SHOW. */
    private static final List<BookingStatus> MANIFEST_EXCLUDED_STATUSES = List.of(
            BookingStatus.PENDING, BookingStatus.CANCELLED);
    private static final String AUDIT_TARGET_DEPARTURE = "LICH_KHOI_HANH_TOUR";
    /** UC17: mục "Sắp tới" của HDV xem tối đa 90 ngày. */
    private static final int MAX_UPCOMING_DAYS = 90;
    private static final DateTimeFormatter VN_DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final DateTimeFormatter VN_DATE_TIME = DateTimeFormatter.ofPattern("HH:mm dd/MM/yyyy");
    private static final DateTimeFormatter VN_TIME = DateTimeFormatter.ofPattern("HH:mm");
    private static final String SYSTEM_ROLE = "SYSTEM";

    private final TourRepository tourRepository;
    private final LichKhoiHanhTourRepository lichKhoiHanhRepository;
    private final DatTourRepository datTourRepository;
    private final NguoiDungRepository nguoiDungRepository;
    private final DatPhongRepository datPhongRepository;
    private final SoKhachRepository soKhachRepository;
    private final GiaoDichSoKhachRepository giaoDichSoKhachRepository;
    private final NhatKyThongBaoRepository nhatKyThongBaoRepository;
    private final DanhGiaRepository danhGiaRepository;
    private final ThanhToanRepository thanhToanRepository;
    private final ThanhToanFactory thanhToanFactory;
    private final TourMapper tourMapper;
    private final AuditLogService auditLogService;
    private final BookingEmailService bookingEmailService;
    private final FolioService folioService;

    // ─────────────────────────────────────────────────────────────────────
    // UC15: Duyệt Tour & Xem Thời tiết/Bản đồ
    // ─────────────────────────────────────────────────────────────────────

    @Override
    @Transactional(readOnly = true)
    public BaseResponsePaging<TourResponse> getDanhSachTour(TourSearchRequest request) {
        int page = Math.max(request.getPage(), 0);
        int size = Math.min(Math.max(request.getSize(), 1), MAX_PAGE_SIZE);
        String keyword = request.getKeyword() != null && !request.getKeyword().isBlank()
                ? request.getKeyword().trim() : null;

        Page<Tour> result = tourRepository.search(
                keyword, request.getMinPrice(), request.getMaxPrice(), PageRequest.of(page, size));

        return BaseResponsePaging.<TourResponse>builder()
                .data(result.getContent().stream().map(this::toTourResponse).toList())
                .page(page)
                .size(size)
                .total(result.getTotalElements())
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public TourResponse getChiTietTour(String id) {
        return toTourResponse(findActiveTour(id));
    }

    // ─────────────────────────────────────────────────────────────────────
    // UC16: Đặt Tour du lịch
    // ─────────────────────────────────────────────────────────────────────

    @Override
    @Transactional
    public DatTourResponse datTour(DatTourRequest request, String username) {
        // Lễ tân / quản lý đặt hộ khách tại quầy: booking KHÔNG gắn tài khoản nhân viên đang đăng nhập
        boolean staff = SecurityUtils.hasAnyRole(BOOKING_STAFF_ROLES);
        NguoiDung nguoiDung = staff ? resolveCustomerForCounter(request.getCustomerId())
                : username != null ? findUser(username) : null;

        // BR-BIZ-04: tài khoản chưa xác thực email không được tự đặt tour
        if (!staff && nguoiDung != null && nguoiDung.getStatus() != UserStatus.ACTIVE) {
            throw error(HttpStatus.FORBIDDEN,
                    "Tài khoản chưa được kích hoạt/xác thực email nên chưa thể đặt tour.");
        }

        // PAY-08: đơn online cần email để nhận mã booking và tra cứu; đơn tại quầy chỉ bắt buộc SĐT
        String contactEmail = request.getContactEmail() == null || request.getContactEmail().isBlank()
                ? null : request.getContactEmail().trim().toLowerCase(Locale.ROOT);
        if (!staff && contactEmail == null) {
            throw error(HttpStatus.BAD_REQUEST, "Email liên hệ là bắt buộc để nhận mã booking và tra cứu đơn");
        }

        LichKhoiHanhTour lich = lichKhoiHanhRepository.findById(request.getLichKhoiHanhId())
                .orElseThrow(() -> error(HttpStatus.NOT_FOUND, "Lịch khởi hành không tồn tại"));
        Tour tour = lich.getTour();
        int participants = request.getNumParticipants();

        if (!Boolean.TRUE.equals(tour.getIsActive())) {
            throw error(HttpStatus.BAD_REQUEST, "Tour hiện không mở bán");
        }
        if (lich.getStatus() != DepartureStatus.SCHEDULED) {
            throw error(HttpStatus.CONFLICT, "Lịch khởi hành này không còn nhận khách");
        }
        // BR-BIZ-32: không đặt tour quá khứ hoặc khởi hành trong < 2 giờ
        if (!tourMapper.isBookable(lich)) {
            throw error(HttpStatus.BAD_REQUEST,
                    "Không thể đặt tour đã qua hoặc khởi hành trong vòng " + MIN_HOURS_BEFORE_DEPARTURE + " giờ tới");
        }

        // Kiểm tra đặt trùng theo tài khoản KHÁCH (không theo nhân viên đặt hộ — một lễ tân đặt cho nhiều khách)
        boolean daoDatTruoc = nguoiDung != null && datTourRepository.existsByNguoiDung_IdAndLichKhoiHanh_IdAndStatusIn(
                nguoiDung.getId(), lich.getId(), List.of(BookingStatus.PENDING, BookingStatus.CONFIRMED));
        if (daoDatTruoc) {
            throw error(HttpStatus.CONFLICT, staff
                    ? "Khách " + nguoiDung.getFullName() + " đã có booking cho lịch khởi hành ngày "
                            + lich.getDepartureDate() + ". Vui lòng kiểm tra lại hoặc chọn lịch khác."
                    : "Bạn đã đặt tour này cho lịch khởi hành ngày " + lich.getDepartureDate()
                            + ". Vui lòng kiểm tra danh sách booking của bạn hoặc chọn lịch khởi hành khác.");
        }

        // UC16: đặt cho nhiều người — phải nhập đủ thông tin từng người tham gia
        List<KhachThamGiaTourRequest> dsKhach = request.getParticipants();
        if (dsKhach.size() != participants) {
            throw error(HttpStatus.BAD_REQUEST,
                    "Vui lòng nhập đủ thông tin " + participants + " người tham gia (hiện có " + dsKhach.size() + ")");
        }
        if (dsKhach.stream().filter(k -> Boolean.TRUE.equals(k.getIsBooker())).count() > 1) {
            throw error(HttpStatus.BAD_REQUEST, "Chỉ một người tham gia được đánh dấu là người đặt tour");
        }

        if (tour.getMinParticipants() != null && participants < tour.getMinParticipants()) {
            throw error(HttpStatus.BAD_REQUEST,
                    "Tour yêu cầu tối thiểu " + tour.getMinParticipants() + " người tham gia");
        }
        // BR-LEGAL-19: participants ≤ chỗ còn lại (kiểm tra sớm để báo lỗi rõ ràng)
        int available = lich.getCapacity() - lich.getBookedSeats();
        if (participants > available) {
            throw error(HttpStatus.CONFLICT,
                    "Không đủ chỗ. Chỗ còn lại: " + available + ", yêu cầu: " + participants);
        }

        // BR16-2: Charge to Room chỉ cho lượt lưu trú CHECKED_IN của chính khách.
        // PAY-11: lễ tân đặt hộ được ghi vào bất kỳ lượt lưu trú CHECKED_IN nào (kể cả khách không có tài khoản).
        DatPhong datPhong = null;
        boolean chargeToRoom = Boolean.TRUE.equals(request.getChargeToRoom());
        if (chargeToRoom) {
            if (staff) {
                datPhong = resolveCheckedInBookingForStaff(request.getDatPhongId());
            } else if (nguoiDung == null) {
                throw error(HttpStatus.BAD_REQUEST,
                        "Ghi chi phí tour vào phòng cần đăng nhập, hoặc nhờ lễ tân đặt hộ theo số phòng");
            } else {
                datPhong = resolveCheckedInBooking(nguoiDung, request.getDatPhongId());
            }
        } else if (!staff) {
            // PAY-12: chống giữ chỗ ảo khi mở cho khách không có tài khoản (đơn tại quầy do lễ tân kiểm soát)
            assertPendingLimit(contactEmail, request.getContactPhone());
        }

        // BR-BIZ-31: trừ chỗ nguyên tử trong DB — 2 khách tranh slot cuối thì chỉ 1 người thắng
        if (lichKhoiHanhRepository.reserveSeats(lich.getId(), participants) == 0) {
            throw error(HttpStatus.CONFLICT, "Lịch khởi hành vừa hết chỗ, vui lòng chọn lịch khác");
        }

        BigDecimal unitPrice = tour.getPricePerPerson();
        DatTour datTour = DatTour.builder()
                .bookingCode(generateBookingCode())
                .lichKhoiHanh(lich)
                .nguoiDung(nguoiDung)
                .datPhong(datPhong)
                .contactName(request.getContactName().trim())
                .contactEmail(contactEmail)
                .contactPhone(request.getContactPhone())
                .specialRequests(request.getSpecialRequests() != null ? request.getSpecialRequests().trim() : null)
                .numParticipants(participants)
                .unitPrice(unitPrice)
                .chargeToRoom(chargeToRoom)
                .status(BookingStatus.PENDING)
                .build();
        for (int i = 0; i < dsKhach.size(); i++) {
            KhachThamGiaTourRequest k = dsKhach.get(i);
            datTour.getParticipants().add(KhachThamGiaTour.builder()
                    .datTour(datTour)
                    .sortOrder(i + 1)
                    .fullName(k.getFullName().trim())
                    .phone(k.getPhone() == null || k.getPhone().isBlank() ? null : k.getPhone().trim())
                    .dateOfBirth(k.getDateOfBirth())
                    .isBooker(Boolean.TRUE.equals(k.getIsBooker()))
                    .build());
        }
        datTourRepository.saveAndFlush(datTour);

        if (chargeToRoom) {
            // PAY-11: Ghi nợ chi phí tour vào sổ Folio phòng ngay lập tức và xác nhận booking
            confirmBooking(datTour);
        }

        log.info("Tạo yêu cầu đặt tour: bookingCode={}, lichId={}, user={}, khach={}, taiQuay={}, status={}",
                datTour.getBookingCode(), lich.getId(), username,
                nguoiDung != null ? nguoiDung.getEmail() : "vang-lai", staff, datTour.getStatus());
        DatTourResponse response = toDatTourResponse(datTour);
        if (!chargeToRoom) {
            // PAY-01: thanh toán 100% qua SePay — QR trả ngay trong response (khách không cần tài khoản)
            ThanhToan thanhToan = thanhToanFactory.taoHoacLayChoDatTour(datTour);
            response.setPayment(thanhToanFactory.toResponse(thanhToan));
        }
        return response;
    }

    @Override
    @Transactional(readOnly = true)
    public PhongLuuTruResponse getPhongDangLuuTru(String username) {
        NguoiDung nguoiDung = findUser(username);
        return datPhongRepository
                .findFirstByNguoiDung_IdAndStatusOrderByCheckInDateDesc(nguoiDung.getId(), BookingStatus.CHECKED_IN)
                .map(dp -> PhongLuuTruResponse.builder()
                        .datPhongId(dp.getId())
                        .bookingCode(dp.getBookingCode())
                        .roomNumber(datPhongRepository.findModule3RoomNumberByBookingId(dp.getId()).orElse(null))
                        .build())
                .orElse(null);
    }

    @Override
    @Transactional(readOnly = true)
    public List<DatTourResponse> getBookingCuaToi(String username) {
        NguoiDung nguoiDung = findUser(username);
        List<DatTour> bookings = datTourRepository.findByNguoiDungEmailOrderByCreatedAtDesc(username);
        if (bookings.isEmpty()) return List.of();

        // UC18: đánh dấu booking đã được khách đánh giá (BR-BIZ-36 — 1 review/booking)
        Map<String, DanhGia> reviews = new HashMap<>();
        danhGiaRepository.findByTargetTypeAndNguoiDung_IdAndTargetIdIn(
                        ReviewTargetType.TOUR, nguoiDung.getId(), bookings.stream().map(DatTour::getId).toList())
                .forEach(dg -> reviews.put(dg.getTargetId(), dg));

        return bookings.stream()
                .map(dt -> {
                    DatTourResponse r = toDatTourResponse(dt);
                    DanhGia dg = reviews.get(dt.getId());
                    r.setReviewed(dg != null);
                    if (dg != null) {
                        r.setMyReviewId(dg.getId());
                        r.setMyRating(dg.getRating());
                        r.setMyComment(dg.getComment());
                    }
                    return r;
                })
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public DatTourResponse getChiTietBooking(String bookingCode, String username, boolean isStaff) {
        DatTour datTour = findBookingByCode(bookingCode);
        if (!isStaff && !isOwner(datTour, username)) {
            throw error(HttpStatus.FORBIDDEN, "Bạn không có quyền xem booking này");
        }
        return toDatTourResponse(datTour);
    }

    @Override
    @Transactional
    public void xacNhanDaThanhToan(String datTourId) {
        DatTour datTour = datTourRepository.findById(datTourId)
                .orElseThrow(() -> error(HttpStatus.NOT_FOUND, "Không tìm thấy booking tour"));
        if (datTour.getStatus() != BookingStatus.PENDING) return;   // idempotent
        confirmBooking(datTour);
    }

    /** PAY-03: chỉ hệ thống hủy booking chưa thanh toán khi quá hạn giữ chỗ — khách không tự hủy. */
    @Override
    @Transactional
    public void huyDoQuaHanThanhToan(String datTourId) {
        datTourRepository.findById(datTourId)
                .filter(dt -> dt.getStatus() == BookingStatus.PENDING)
                .ifPresent(this::cancelUnpaidBooking);
    }

    @Override
    @Transactional(readOnly = true)
    public BaseResponsePaging<DatTourResponse> getAllBookings(int page, int size) {
        int safePage = Math.max(page, 0);
        int safeSize = Math.min(Math.max(size, 1), MAX_PAGE_SIZE);
        Page<DatTour> result = datTourRepository.findAllByOrderByCreatedAtDesc(PageRequest.of(safePage, safeSize));
        return BaseResponsePaging.<DatTourResponse>builder()
                .data(result.getContent().stream().map(this::toDatTourResponse).toList())
                .page(safePage)
                .size(safeSize)
                .total(result.getTotalElements())
                .build();
    }

    @Override
    @Transactional
    public DatTourResponse adminCapNhatTrangThai(String id, BookingStatus status) {
        if (status == null || !ADMIN_ALLOWED_STATUSES.contains(status)) {
            throw error(HttpStatus.BAD_REQUEST,
                    "Admin/Manager chỉ được đặt trạng thái: XÁC NHẬN (CONFIRMED) hoặc HỦY (CANCELLED). "
                    + "Việc xác nhận COMPLETED / NO_SHOW do Hướng dẫn viên thực hiện sau chuyến đi.");
        }
        DatTour datTour = datTourRepository.findById(id)
                .orElseThrow(() -> error(HttpStatus.NOT_FOUND, "Không tìm thấy booking tour"));
        if (datTour.getStatus() == status) {
            return toDatTourResponse(datTour);
        }
        if (datTour.getStatus() == BookingStatus.CANCELLED) {
            throw error(HttpStatus.BAD_REQUEST, "Booking đã hủy, không thể đổi trạng thái");
        }
        if (datTour.getStatus() == BookingStatus.COMPLETED || datTour.getStatus() == BookingStatus.NO_SHOW) {
            throw error(HttpStatus.BAD_REQUEST,
                    "Booking đã hoàn thành/vắng mặt, không thể đổi trạng thái");
        }
        if (datTour.getStatus() != BookingStatus.PENDING) {
            // Booking đã thanh toán / đã xác nhận không được hủy (dự án không hỗ trợ hủy, hoàn tiền)
            throw error(HttpStatus.BAD_REQUEST, "Chỉ booking đang chờ thanh toán (PENDING) mới được xác nhận hoặc hủy");
        }
        if (status == BookingStatus.CANCELLED) {
            cancelUnpaidBooking(datTour);
        } else {
            // PAY-02: booking online được xác nhận tự động khi SePay báo nhận đủ tiền.
            // Admin chỉ xác nhận tay booking Charge to Room (chi phí ghi vào folio, trả lúc check-out).
            if (!Boolean.TRUE.equals(datTour.getChargeToRoom())
                    && !thanhToanRepository.existsByDatTour_IdAndStatus(datTour.getId(), PaymentStatus.SUCCEEDED)) {
                throw error(HttpStatus.BAD_REQUEST,
                        "Booking chưa thanh toán. Hệ thống tự xác nhận khi nhận đủ tiền chuyển khoản.");
            }
            confirmBooking(datTour);
        }
        return toDatTourResponse(datTour);
    }

    /** PENDING → CONFIRMED: ghi chi phí vào folio nếu Charge to Room, xếp hàng email lịch trình tour (UC16 — không phát vé QR). */
    private void confirmBooking(DatTour datTour) {
        BigDecimal totalAmount = datTour.getUnitPrice()
                .multiply(BigDecimal.valueOf(datTour.getNumParticipants()));
        if (Boolean.TRUE.equals(datTour.getChargeToRoom())) {
            DatPhong datPhong = datTour.getDatPhong();
            if (datPhong == null) {
                throw error(HttpStatus.BAD_REQUEST, "Booking tour không gắn với lượt lưu trú phòng nào để ghi nợ");
            }
            // Chống ghi nợ trùng lặp
            if (!giaoDichSoKhachRepository.existsBySourceRefTypeAndSourceRefId(SourceRefType.TOUR_BOOKING, datTour.getId())) {
                SoKhach soKhach = soKhachRepository.findByDatPhong_IdAndStatus(datPhong.getId(), OpenClosedStatus.OPEN)
                        .orElseGet(() -> {
                            FolioResponse fr = folioService.autoCreateFolioForCheckedInBooking(datPhong);
                            return fr != null ? soKhachRepository.findById(fr.getId()).orElse(null) : null;
                        });
                if (soKhach == null) {
                    throw error(HttpStatus.BAD_REQUEST,
                            "Không tìm thấy hoặc không thể mở sổ Folio lưu trú để ghi chi phí tour");
                }
                giaoDichSoKhachRepository.insertFolioTransaction(
                        soKhach.getId(), TransactionType.TOUR.name(), Direction.DEBIT.name(), totalAmount,
                        truncate("Tour " + datTour.getLichKhoiHanh().getTour().getName(), 255),
                        SourceRefType.TOUR_BOOKING.name(), datTour.getId(), LocalDate.now(VN_ZONE), null);
            }
        }
        datTour.setStatus(BookingStatus.CONFIRMED);
        datTourRepository.saveAndFlush(datTour);
        queueItineraryNotification(datTour, datTour.getLichKhoiHanh().getTour(),
                datTour.getLichKhoiHanh(), totalAmount);
        bookingEmailService.guiEmailDatTourThanhCong(datTour);
    }

    @Override
    @Transactional
    public DatTourResponse huongDanVienCapNhatTrangThai(String bookingId, BookingStatus status, String hdvEmail) {
        if (status == null || !HDV_ALLOWED_STATUSES.contains(status)) {
            throw error(HttpStatus.BAD_REQUEST,
                    "Hướng dẫn viên chỉ được điểm danh: CÓ MẶT (COMPLETED) hoặc VẮNG MẶT (NO_SHOW).");
        }
        DatTour datTour = datTourRepository.findById(bookingId)
                .orElseThrow(() -> error(HttpStatus.NOT_FOUND, "Không tìm thấy đơn đặt tour"));

        // Khóa dòng lịch khởi hành: điểm danh và đóng danh sách không chạy xen nhau (EF17-F)
        LichKhoiHanhTour lich = lockDepartureOfGuide(datTour.getLichKhoiHanh().getId(), hdvEmail);
        ensureAttendanceOpen(lich);
        ensureDepartureDayReached(lich);
        ensureBeforeAttendanceDeadline(lich);
        ensureAttendable(datTour);

        // Điểm danh cả đơn = điểm danh cùng kết quả cho mọi người tham gia
        ParticipantAttendance ketQua = status == BookingStatus.COMPLETED
                ? ParticipantAttendance.PRESENT : ParticipantAttendance.ABSENT;
        datTour.getParticipants().forEach(k -> k.setAttendanceStatus(ketQua));
        datTour.setStatus(status);
        datTourRepository.save(datTour);
        log.info("HDV {} điểm danh đơn {} → {}", hdvEmail, bookingId, status);
        return toDatTourResponse(datTour);
    }

    @Override
    @Transactional
    public DatTourResponse diemDanhKhachThamGia(String bookingId, String participantId,
                                                ParticipantAttendance status, String hdvEmail) {
        if (status == null) {
            throw error(HttpStatus.BAD_REQUEST, "Kết quả điểm danh phải là CÓ MẶT (PRESENT) hoặc VẮNG MẶT (ABSENT).");
        }
        DatTour datTour = datTourRepository.findById(bookingId)
                .orElseThrow(() -> error(HttpStatus.NOT_FOUND, "Không tìm thấy đơn đặt tour"));
        KhachThamGiaTour khach = datTour.getParticipants().stream()
                .filter(k -> k.getId().equals(participantId))
                .findFirst()
                .orElseThrow(() -> error(HttpStatus.NOT_FOUND, "Không tìm thấy người tham gia trong đơn này"));

        // Khóa dòng lịch khởi hành: điểm danh và đóng danh sách không chạy xen nhau (EF17-F)
        LichKhoiHanhTour lich = lockDepartureOfGuide(datTour.getLichKhoiHanh().getId(), hdvEmail);
        ensureAttendanceOpen(lich);
        ensureDepartureDayReached(lich);
        ensureBeforeAttendanceDeadline(lich);
        ensureAttendable(datTour);

        khach.setAttendanceStatus(status);
        dongBoTrangThaiDon(datTour);
        datTourRepository.save(datTour);
        log.info("HDV {} điểm danh khách {} (đơn {}) → {}, đơn → {}",
                hdvEmail, participantId, datTour.getBookingCode(), status, datTour.getStatus());
        return toDatTourResponse(datTour);
    }

    /**
     * UC17: suy trạng thái đơn từ điểm danh từng người. Đơn cũ không có danh sách người tham gia
     * thì giữ nguyên (điểm danh theo cả đơn).
     */
    private static void dongBoTrangThaiDon(DatTour datTour) {
        List<KhachThamGiaTour> ds = datTour.getParticipants();
        if (ds.isEmpty()) return;
        if (ds.stream().anyMatch(k -> k.getAttendanceStatus() == null)) {
            datTour.setStatus(BookingStatus.CONFIRMED);
        } else if (ds.stream().anyMatch(k -> k.getAttendanceStatus() == ParticipantAttendance.PRESENT)) {
            datTour.setStatus(BookingStatus.COMPLETED);
        } else {
            datTour.setStatus(BookingStatus.NO_SHOW);
        }
    }

    /** Đơn có ít nhất 1 khách Có mặt — kể cả đơn chưa điểm danh hết cả đoàn. */
    private static boolean coKhachCoMat(DatTour datTour) {
        return datTour.getStatus() == BookingStatus.COMPLETED
                || datTour.getParticipants().stream()
                        .anyMatch(k -> k.getAttendanceStatus() == ParticipantAttendance.PRESENT);
    }

    @Override
    @Transactional
    public DatTourResponse capNhatGhiChuDiemDanh(String bookingId, String attendanceNote, String hdvEmail) {
        DatTour datTour = datTourRepository.findById(bookingId)
                .orElseThrow(() -> error(HttpStatus.NOT_FOUND, "Không tìm thấy đơn đặt tour"));
        LichKhoiHanhTour lich = lockDepartureOfGuide(datTour.getLichKhoiHanh().getId(), hdvEmail);
        ensureAttendanceOpen(lich);
        ensureDepartureDayReached(lich);
        ensureBeforeAttendanceDeadline(lich);
        ensureAttendable(datTour);

        String note = attendanceNote != null ? attendanceNote.trim() : null;
        if (note != null && note.length() > 500) {
            throw error(HttpStatus.BAD_REQUEST, "Ghi chú điểm danh tối đa 500 ký tự");
        }
        datTour.setAttendanceNote(note == null || note.isEmpty() ? null : note);
        datTourRepository.save(datTour);
        return toDatTourResponse(datTour);
    }

    // ─────────────────────────────────────────────────────────────────────
    // Private helpers
    // ─────────────────────────────────────────────────────────────────────

    /**
     * Hủy booking CHƯA thanh toán (quá hạn giữ chỗ / admin hủy yêu cầu chưa trả tiền): hoàn chỗ.
     * Chưa thanh toán nên không có tiền để hoàn, folio chưa ghi gì (folio chỉ ghi khi xác nhận).
     */
    private void cancelUnpaidBooking(DatTour datTour) {
        lichKhoiHanhRepository.releaseSeats(datTour.getLichKhoiHanh().getId(), datTour.getNumParticipants());
        datTour.setStatus(BookingStatus.CANCELLED);
        datTour.setCancelledAt(LocalDateTime.now(VN_ZONE));
        datTourRepository.save(datTour);
        // Vô hiệu QR đang chờ để tiền chuyển sau đó không xác nhận một booking đã hủy (PAY-05)
        thanhToanRepository.findFirstByDatTour_IdAndStatusOrderByCreatedAtDesc(datTour.getId(), PaymentStatus.INITIATED)
                .ifPresent(tt -> {
                    tt.setStatus(PaymentStatus.FAILED);
                    thanhToanRepository.save(tt);
                });
    }

    /**
     * Lễ tân đặt hộ: tài khoản khách được chọn (null = khách vãng lai). Không nhận tài khoản đã vô hiệu hóa / ẩn danh.
     */
    private NguoiDung resolveCustomerForCounter(String customerId) {
        if (customerId == null || customerId.isBlank()) {
            return null;
        }
        NguoiDung khach = nguoiDungRepository.findById(customerId)
                .orElseThrow(() -> error(HttpStatus.NOT_FOUND, "Không tìm thấy tài khoản khách hàng"));
        if (khach.getStatus() == UserStatus.DISABLED || khach.getStatus() == UserStatus.ANONYMIZED) {
            throw error(HttpStatus.BAD_REQUEST, "Tài khoản khách đã bị vô hiệu hóa, không thể gắn booking");
        }
        return khach;
    }

    /** PAY-11: lễ tân ghi tour vào lượt lưu trú CHECKED_IN bất kỳ (khách có hoặc không có tài khoản). */
    private DatPhong resolveCheckedInBookingForStaff(String datPhongId) {
        if (datPhongId == null || datPhongId.isBlank()) {
            throw error(HttpStatus.BAD_REQUEST, "Vui lòng chọn lượt lưu trú để ghi chi phí tour");
        }
        return datPhongRepository.findByIdAndStatus(datPhongId, BookingStatus.CHECKED_IN)
                .orElseThrow(() -> error(HttpStatus.BAD_REQUEST, "Lượt lưu trú không ở trạng thái CHECKED_IN"));
    }

    /** PAY-12: mỗi email / SĐT tối đa MAX_PENDING_PER_CONTACT booking chờ thanh toán. */
    private void assertPendingLimit(String email, String phone) {
        long pending = Math.max(
                datTourRepository.countByContactEmailIgnoreCaseAndStatus(email, BookingStatus.PENDING),
                phone == null ? 0 : datTourRepository.countByContactPhoneAndStatus(phone, BookingStatus.PENDING));
        if (pending >= MAX_PENDING_PER_CONTACT) {
            throw error(HttpStatus.CONFLICT, "Bạn đang có " + pending
                    + " booking chờ thanh toán. Vui lòng hoàn tất thanh toán hoặc bỏ booking cũ chưa thanh toán rồi đặt lại.");
        }
    }

    private DatPhong resolveCheckedInBooking(NguoiDung nguoiDung, String datPhongId) {
        Optional<DatPhong> datPhong = datPhongId != null && !datPhongId.isBlank()
                ? datPhongRepository.findByIdAndStatusAndNguoiDung_Id(datPhongId, BookingStatus.CHECKED_IN, nguoiDung.getId())
                : datPhongRepository.findFirstByNguoiDung_IdAndStatusOrderByCheckInDateDesc(nguoiDung.getId(), BookingStatus.CHECKED_IN);
        return datPhong.orElseThrow(() -> error(HttpStatus.BAD_REQUEST,
                "Chỉ có thể ghi nợ vào phòng khi bạn đang lưu trú (CHECKED_IN)"));
    }

    /**
     * UC16 (BR16-3): tour không phát hành vé QR. Sau khi booking được xác nhận, hệ thống ghi nhận yêu cầu gửi
     * <b>lịch trình tour</b> và <b>thông tin liên hệ của Hướng dẫn viên được phân công</b> (BR-LEGAL-17)
     * vào nhat_ky_thong_bao (QUEUED). Việc gửi thực tế do Email/SMS provider đảm nhận.
     *
     * <p>Chuyến chưa phân công HDV: các trường guide* để null, email ghi rõ sẽ thông báo trước ngày khởi hành.
     */
    private void queueItineraryNotification(DatTour datTour, Tour tour,
                                            LichKhoiHanhTour lich, BigDecimal totalAmount) {
        String recipient = datTour.getContactEmail() != null ? datTour.getContactEmail()
                : datTour.getNguoiDung() != null ? datTour.getNguoiDung().getEmail() : null;
        if (recipient == null) {
            // Đơn tại quầy không có email: lễ tân đưa lịch trình trực tiếp cho khách
            log.info("Booking {} không có email liên hệ — bỏ qua email lịch trình", datTour.getBookingCode());
            return;
        }
        NguoiDung guide = lich.getGuide();
        String payload = JsonPayloadBuilder.create()
                .put("bookingCode", datTour.getBookingCode())
                .put("tourName", tour.getName())
                .put("tourCode", tour.getCode())
                .put("itinerary", tour.getItinerary())
                .putNumber("durationHours", tour.getDurationHours())
                .put("meetingPoint", tour.getMeetingPoint())
                .putAsText("departureDate", lich.getDepartureDate())
                .putAsText("departureTime", lich.getDepartureTime())
                .putNumber("participants", datTour.getNumParticipants())
                .putNumber("totalAmount", totalAmount)
                .put("guideName", guide != null ? guide.getFullName() : null)
                .put("guidePhone", guide != null ? guide.getPhone() : null)
                .put("guideEmail", guide != null ? guide.getEmail() : null)
                .build();
        nhatKyThongBaoRepository.save(NhatKyThongBao.builder()
                .channel("EMAIL")
                .templateCode("TOUR_ITINERARY")
                .recipient(recipient)
                .subject(truncate("Lịch trình tour " + tour.getName() + " - " + datTour.getBookingCode(), 200))
                .payload(payload)
                .status("QUEUED")
                .build());
    }

    /** UC18-EX2: ghi nhận email mời khách đánh giá sau khi tour hoàn thành. */
    private void queueReviewInvitation(DatTour datTour) {
        NguoiDung customer = datTour.getNguoiDung();
        if (customer == null || customer.getEmail() == null) return;
        Tour tour = datTour.getLichKhoiHanh().getTour();
        String payload = JsonPayloadBuilder.create()
                .put("bookingCode", datTour.getBookingCode())
                .putAsText("datTourId", datTour.getId())
                .put("tourName", tour.getName())
                .put("reviewUrl", "/my-bookings?tab=tour")
                .build();
        nhatKyThongBaoRepository.save(NhatKyThongBao.builder()
                .channel("EMAIL")
                .templateCode("TOUR_REVIEW_INVITE")
                .recipient(customer.getEmail())
                .subject(truncate("Mời bạn đánh giá tour " + tour.getName(), 200))
                .payload(payload)
                .status("QUEUED")
                .build());
    }

    private boolean isOwner(DatTour datTour, String username) {
        return datTour.getNguoiDung() != null && datTour.getNguoiDung().getEmail().equalsIgnoreCase(username);
    }

    private Tour findActiveTour(String id) {
        return tourRepository.findById(id)
                .filter(t -> Boolean.TRUE.equals(t.getIsActive()))
                .orElseThrow(() -> error(HttpStatus.NOT_FOUND, "Tour không tồn tại hoặc đã ngừng mở bán"));
    }

    private NguoiDung findUser(String username) {
        return nguoiDungRepository.findByEmail(username)
                .orElseThrow(() -> error(HttpStatus.UNAUTHORIZED, "Người dùng không tồn tại"));
    }

    private DatTour findBookingByCode(String bookingCode) {
        return datTourRepository.findByBookingCode(bookingCode)
                .orElseThrow(() -> error(HttpStatus.NOT_FOUND, "Không tìm thấy booking tour: " + bookingCode));
    }

    private TourResponse toTourResponse(Tour tour) {
        List<LichKhoiHanhTour> departures = lichKhoiHanhRepository
                .findAvailableByTour(tour.getId(), LocalDate.now(VN_ZONE), DepartureStatus.SCHEDULED)
                .stream()
                .filter(tourMapper::isBookable)
                .toList();
        TourResponse response = tourMapper.toTourResponse(tour, departures);
        // UC18: điểm đánh giá tổng hợp hiển thị ở danh sách/chi tiết tour
        Double avg = danhGiaRepository.avgTourRating(tour.getId());
        response.setAverageRating(avg != null ? Math.round(avg * 10) / 10.0 : null);
        response.setReviewCount(danhGiaRepository.countTourReviews(tour.getId()));
        return response;
    }

    private DatTourResponse toDatTourResponse(DatTour dt) {
        return tourMapper.toDatTourResponse(dt);
    }

    /** TOUR-yyyyMMdd-XXXXXX = 20 ký tự, khớp VARCHAR(20) của dat_tour.booking_code. */
    private String generateBookingCode() {
        String datePart = LocalDate.now(VN_ZONE).format(DateTimeFormatter.ofPattern("yyyyMMdd"));
        String random = UUID.randomUUID().toString().replace("-", "").substring(0, 6).toUpperCase();
        return "TOUR-" + datePart + "-" + random;
    }

    private static CommonException error(HttpStatus status, String message) {
        CommonException ex = new CommonException(message);
        ex.setHttpStatus(status);
        return ex;
    }

    private static String truncate(String value, int max) {
        return value.length() <= max ? value : value.substring(0, max);
    }

    @Override
    @Transactional(readOnly = true)
    public List<com.dev.backend.dto.response.LichKhoiHanhResponse> getMyAssignedTours(String guideEmail, LocalDate date) {
        NguoiDung guide = nguoiDungRepository.findByEmail(guideEmail)
                .orElseThrow(() -> error(HttpStatus.NOT_FOUND, "Không tìm thấy hướng dẫn viên"));
        List<LichKhoiHanhTour> ds = lichKhoiHanhRepository.findByGuideAndDate(guide.getId(), date);
        return ds.stream().map(tourMapper::toLichKhoiHanhResponse).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<com.dev.backend.dto.response.LichKhoiHanhResponse> getMyUpcomingTours(String guideEmail, int soNgay) {
        NguoiDung guide = nguoiDungRepository.findByEmail(guideEmail)
                .orElseThrow(() -> error(HttpStatus.NOT_FOUND, "Không tìm thấy hướng dẫn viên"));
        LocalDate homNay = LocalDate.now(VN_ZONE);
        int khoang = Math.min(Math.max(soNgay, 1), MAX_UPCOMING_DAYS);
        return lichKhoiHanhRepository.findByGuideBetween(guide.getId(), homNay, homNay.plusDays(khoang))
                .stream().map(tourMapper::toLichKhoiHanhResponse).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<DatTourResponse> getTourManifest(String departureId, String guideEmail) {
        LichKhoiHanhTour lich = lichKhoiHanhRepository.findById(departureId)
                .orElseThrow(() -> error(HttpStatus.NOT_FOUND, "Không tìm thấy lịch khởi hành"));
        ensureAssignedGuide(lich, guideEmail);
        List<DatTour> dsKhach = datTourRepository.findByLichKhoiHanhExcludingStatuses(
                departureId, MANIFEST_EXCLUDED_STATUSES); // chỉ CONFIRMED, COMPLETED, NO_SHOW
        return dsKhach.stream().map(this::toDatTourResponse).toList();
    }

    @Override
    @Transactional
    public com.dev.backend.dto.response.LichKhoiHanhResponse dongDanhSachDiemDanh(String departureId, String guideEmail) {
        LichKhoiHanhTour lich = lockDepartureOfGuide(departureId, guideEmail);
        if (lich.getStatus() == DepartureStatus.CANCELLED) {
            throw error(HttpStatus.CONFLICT, "Chuyến đi đã bị hủy, không thể đóng danh sách điểm danh.");
        }
        if (!isAttendanceOpen(lich)) {
            // EF17-F: thao tác gửi trùng — không ghi đè thời gian khởi hành thực tế
            throw error(HttpStatus.CONFLICT, "Danh sách điểm danh của chuyến đi này đã được đóng trước đó.");
        }
        ensureDepartureDayReached(lich);
        ensureBeforeAttendanceDeadline(lich);

        List<DatTour> dsKhach = datTourRepository.findByLichKhoiHanhExcludingStatuses(
                departureId, MANIFEST_EXCLUDED_STATUSES);
        List<String> chuaDiemDanh = dsKhach.stream()
                .filter(dt -> dt.getStatus() == BookingStatus.CONFIRMED)
                .map(DatTour::getId)
                .toList();
        if (!chuaDiemDanh.isEmpty()) {
            // EF17-B: trả kèm danh sách id đơn chưa điểm danh để giao diện làm nổi bật
            CommonException ex = error(HttpStatus.CONFLICT,
                    "Chuyến đi " + moTaChuyen(lich) + " còn " + chuaDiemDanh.size() + "/" + dsKhach.size()
                            + " đơn chưa điểm danh đủ khách. Vui lòng điểm danh tất cả khách trước khi đóng danh sách.");
            ex.setData(chuaDiemDanh);
            throw ex;
        }
        long coMat = dsKhach.stream().filter(dt -> dt.getStatus() == BookingStatus.COMPLETED).count();
        if (coMat == 0) {
            // BR17-13 / EF17-I: không có khách Có mặt thì không thể khởi hành — báo rõ lý do của chuyến này
            throw error(HttpStatus.CONFLICT, dsKhach.isEmpty()
                    ? "Không thể khởi hành: chuyến đi " + moTaChuyen(lich) + " không có khách nào trong danh sách điểm danh."
                            + " Vui lòng liên hệ Quản trị viên để hủy chuyến."
                    : "Không thể khởi hành: cả " + dsKhach.size() + " đơn của chuyến đi " + moTaChuyen(lich)
                            + " đều Vắng mặt, không có khách Có mặt. Vui lòng liên hệ Quản trị viên để hủy chuyến.");
        }

        lich.setStatus(DepartureStatus.DEPARTED);
        lich.setActualDepartureAt(LocalDateTime.now(VN_ZONE));
        lichKhoiHanhRepository.save(lich);

        long vangMat = dsKhach.size() - coMat;
        auditLogService.log(AuditAction.TOUR_ATTENDANCE_CLOSED, AUDIT_TARGET_DEPARTURE, lich.getId(),
                "coMat=" + coMat + ";vangMat=" + vangMat);
        log.info("HDV {} đóng danh sách điểm danh chuyến {} (có mặt {}, vắng {})", guideEmail, departureId, coMat, vangMat);
        return tourMapper.toLichKhoiHanhResponse(lich);
    }

    @Override
    @Transactional
    public com.dev.backend.dto.response.LichKhoiHanhResponse hoanThanhChuyenDi(String departureId, String guideEmail) {
        LichKhoiHanhTour lich = lockDepartureOfGuide(departureId, guideEmail);
        switch (lich.getStatus()) {
            case COMPLETED -> throw error(HttpStatus.CONFLICT, "Tour đã được kết thúc trước đó.");
            case CANCELLED -> throw error(HttpStatus.CONFLICT, "Chuyến đi đã bị hủy, không thể kết thúc tour.");
            default -> { /* kiểm tra tiếp bên dưới */ }
        }
        if (lich.getStatus() != DepartureStatus.DEPARTED || lich.getActualDepartureAt() == null) {
            throw error(HttpStatus.CONFLICT, "Phải đóng danh sách điểm danh trước khi kết thúc tour.");
        }
        ensureDepartureDayReached(lich);

        lich.setStatus(DepartureStatus.COMPLETED);
        lich.setActualCompletionAt(LocalDateTime.now(VN_ZONE));
        lichKhoiHanhRepository.save(lich);

        // UC18-EX2: chỉ mời đánh giá các đơn Có mặt (BR17-9)
        List<DatTour> dsKhach = datTourRepository.findByLichKhoiHanhExcludingStatuses(
                departureId, MANIFEST_EXCLUDED_STATUSES);
        int soLoiMoi = 0;
        for (DatTour dt : dsKhach) {
            if (dt.getStatus() == BookingStatus.COMPLETED) {
                queueReviewInvitation(dt);
                soLoiMoi++;
            }
        }
        auditLogService.log(AuditAction.TOUR_COMPLETED, AUDIT_TARGET_DEPARTURE, lich.getId(),
                "loiMoiDanhGia=" + soLoiMoi);
        log.info("HDV {} kết thúc tour, chuyến {} — gửi {} lời mời đánh giá", guideEmail, departureId, soLoiMoi);
        return tourMapper.toLichKhoiHanhResponse(lich);
    }

    @Override
    @Transactional(readOnly = true)
    public List<String> timLichQuaHanDiemDanh() {
        LocalDateTime now = LocalDateTime.now(VN_ZONE);
        return lichKhoiHanhRepository.findAttendanceOpenUpTo(now.toLocalDate()).stream()
                .filter(l -> TourMapper.isAttendanceOverdue(l, now))
                .map(LichKhoiHanhTour::getId)
                .toList();
    }

    @Override
    @Transactional
    public boolean tuDongDongDiemDanh(String departureId) {
        LichKhoiHanhTour lich = lichKhoiHanhRepository.findByIdForUpdate(departureId).orElse(null);
        LocalDateTime now = LocalDateTime.now(VN_ZONE);
        // Kiểm tra lại sau khi khóa dòng: HDV có thể vừa đóng danh sách
        if (lich == null || !TourMapper.isAttendanceOverdue(lich, now)) {
            return false;
        }
        List<DatTour> dsKhach = datTourRepository.findByLichKhoiHanhExcludingStatuses(
                departureId, MANIFEST_EXCLUDED_STATUSES);
        long coMat = dsKhach.stream().filter(TourServiceImpl::coKhachCoMat).count();
        if (coMat == 0) {
            // BR17-13: không có khách Có mặt → giữ nguyên trạng thái, chờ Quản trị viên hủy chuyến
            long chuaDiemDanhHet = dsKhach.stream().filter(dt -> dt.getStatus() == BookingStatus.CONFIRMED).count();
            log.info("Chuyến {} ({}) quá hạn điểm danh, giữ nguyên trạng thái — lý do: {}", departureId, moTaChuyen(lich),
                    dsKhach.isEmpty() ? "không có khách trong danh sách điểm danh"
                            : chuaDiemDanhHet > 0
                                    ? "HDV chưa điểm danh " + chuaDiemDanhHet + "/" + dsKhach.size() + " đơn và không có khách Có mặt"
                                    : "tất cả " + dsKhach.size() + " đơn đều Vắng mặt");
            return false;
        }

        // BR17-12: khách chưa điểm danh khi hết hạn được ghi nhận Vắng mặt
        int tuDongVang = 0;
        for (DatTour dt : dsKhach) {
            if (dt.getStatus() == BookingStatus.CONFIRMED) {
                if (dt.getParticipants().isEmpty()) {
                    dt.setStatus(BookingStatus.NO_SHOW);
                } else {
                    dt.getParticipants().stream()
                            .filter(k -> k.getAttendanceStatus() == null)
                            .forEach(k -> k.setAttendanceStatus(ParticipantAttendance.ABSENT));
                    dongBoTrangThaiDon(dt);
                }
                tuDongVang++;
            }
        }
        coMat = dsKhach.stream().filter(dt -> dt.getStatus() == BookingStatus.COMPLETED).count();
        datTourRepository.saveAll(dsKhach);

        // Thời gian khởi hành thực tế = thời điểm danh sách đóng theo quy tắc (hạn chót điểm danh)
        lich.setStatus(DepartureStatus.DEPARTED);
        lich.setActualDepartureAt(TourMapper.attendanceDeadline(lich));
        lichKhoiHanhRepository.save(lich);

        long vangMat = dsKhach.size() - coMat;
        auditLogService.logAs(null, SYSTEM_ROLE, AuditAction.TOUR_ATTENDANCE_AUTO_CLOSED, AUDIT_TARGET_DEPARTURE,
                lich.getId(), "coMat=" + coMat + ";vangMat=" + vangMat + ";tuDongVangMat=" + tuDongVang);
        log.info("Hệ thống tự đóng danh sách điểm danh chuyến {} (có mặt {}, vắng {}, tự ghi vắng {})",
                departureId, coMat, vangMat, tuDongVang);
        return true;
    }

    // ── UC17 helpers ──────────────────────────────────────────────────────

    /** UC17: mô tả ngắn 1 chuyến đi ("Tour A — 20/10/2025 07:30") để thông báo nêu rõ chuyến nào. */
    private String moTaChuyen(LichKhoiHanhTour lich) {
        String tenTour = lich.getTour() != null ? lich.getTour().getName() : "không rõ tour";
        String ngay = lich.getDepartureDate() != null ? lich.getDepartureDate().format(VN_DATE) : "chưa có ngày";
        String gio = lich.getDepartureTime() != null ? " " + lich.getDepartureTime().format(VN_TIME) : "";
        return "“" + tenTour + "” khởi hành " + ngay + gio;
    }

    /** Khóa dòng lịch khởi hành (SELECT … FOR UPDATE) và kiểm tra đúng HDV được phân công. */
    private LichKhoiHanhTour lockDepartureOfGuide(String departureId, String guideEmail) {
        LichKhoiHanhTour lich = lichKhoiHanhRepository.findByIdForUpdate(departureId)
                .orElseThrow(() -> error(HttpStatus.NOT_FOUND, "Không tìm thấy lịch khởi hành"));
        ensureAssignedGuide(lich, guideEmail);
        return lich;
    }

    /** BR-BIZ-34 / BR17-1: chỉ HDV được phân công cho chuyến mới được thao tác. */
    private void ensureAssignedGuide(LichKhoiHanhTour lich, String guideEmail) {
        boolean duocPhanCong = lich.getGuide() != null && guideEmail != null
                && lich.getGuide().getEmail().equalsIgnoreCase(guideEmail);
        if (!duocPhanCong) {
            throw error(HttpStatus.FORBIDDEN, "Bạn không được phân công cho chuyến đi này (BR-BIZ-34).");
        }
    }

    /**
     * Danh sách điểm danh còn mở: chuyến SCHEDULED / FULL.
     * Tương thích dữ liệu cũ: chuyến DEPARTED nhưng chưa có actual_departure_at (do job tự động chuyển trạng thái
     * trước đây) vẫn cho HDV điểm danh và đóng danh sách.
     */
    private boolean isAttendanceOpen(LichKhoiHanhTour lich) {
        return TourMapper.isAttendanceOpen(lich);
    }

    /** EF17-C / EF17-E: chặn điểm danh khi danh sách đã đóng hoặc chuyến đã hủy. */
    private void ensureAttendanceOpen(LichKhoiHanhTour lich) {
        if (lich.getStatus() == DepartureStatus.CANCELLED) {
            throw error(HttpStatus.CONFLICT, "Chuyến đi đã bị hủy, không thể điểm danh.");
        }
        if (!isAttendanceOpen(lich)) {
            throw error(HttpStatus.CONFLICT, "Danh sách điểm danh đã đóng, không thể thay đổi kết quả điểm danh.");
        }
    }

    /**
     * UC17 (BR17-11): điểm danh và cập nhật trạng thái chuyến chỉ mở từ 00:00 ngày khởi hành (giờ Việt Nam).
     * Trước đó HDV chỉ xem được danh sách đoàn khách.
     */
    private void ensureDepartureDayReached(LichKhoiHanhTour lich) {
        if (LocalDate.now(VN_ZONE).isBefore(lich.getDepartureDate())) {
            throw error(HttpStatus.CONFLICT, "Chưa đến ngày khởi hành (" + lich.getDepartureDate().format(VN_DATE)
                    + "). Điểm danh và cập nhật tour được mở từ 00:00 ngày khởi hành.");
        }
    }

    /**
     * UC17 (BR17-12): điểm danh, ghi chú và đóng danh sách chỉ được thực hiện đến giờ khởi hành + 30 phút.
     * Sau thời điểm này hệ thống tự đóng danh sách (TourDepartureScheduler).
     */
    private void ensureBeforeAttendanceDeadline(LichKhoiHanhTour lich) {
        LocalDateTime deadline = TourMapper.attendanceDeadline(lich);
        if (deadline != null && LocalDateTime.now(VN_ZONE).isAfter(deadline)) {
            throw error(HttpStatus.CONFLICT, "Chuyến đi " + moTaChuyen(lich) + " đã quá hạn điểm danh ("
                    + deadline.format(VN_DATE_TIME) + "). Danh sách điểm danh được đóng sau giờ khởi hành "
                    + TourMapper.ATTENDANCE_GRACE_MINUTES + " phút.");
        }
    }

    /** Chỉ điểm danh các đơn đã xác nhận (CONFIRMED) hoặc đã điểm danh (COMPLETED / NO_SHOW). */
    private void ensureAttendable(DatTour datTour) {
        BookingStatus st = datTour.getStatus();
        if (st != BookingStatus.CONFIRMED && st != BookingStatus.COMPLETED && st != BookingStatus.NO_SHOW) {
            throw error(HttpStatus.BAD_REQUEST,
                    "Chỉ điểm danh được đơn đã xác nhận. Trạng thái hiện tại của đơn: " + st);
        }
    }
}
