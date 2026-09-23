package com.dev.backend.service.impl;

import com.dev.backend.constant.enums.BookingStatus;
import com.dev.backend.constant.enums.DepartureStatus;
import com.dev.backend.constant.enums.Direction;
import com.dev.backend.constant.enums.OpenClosedStatus;
import com.dev.backend.constant.enums.SourceRefType;
import com.dev.backend.constant.enums.TransactionType;
import com.dev.backend.constant.enums.UserStatus;
import com.dev.backend.dto.request.DatTourRequest;
import com.dev.backend.dto.request.TourSearchRequest;
import com.dev.backend.dto.response.BaseResponsePaging;
import com.dev.backend.dto.response.DatTourResponse;
import com.dev.backend.dto.response.PhongLuuTruResponse;
import com.dev.backend.dto.response.TourResponse;
import com.dev.backend.dto.response.WeatherResponse;
import com.dev.backend.entity.*;
import com.dev.backend.exception.customize.CommonException;
import com.dev.backend.repository.*;
import com.dev.backend.service.TourService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.RestTemplate;

import java.math.BigDecimal;
import java.time.Instant;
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

    private final TourRepository tourRepository;
    private final LichKhoiHanhTourRepository lichKhoiHanhRepository;
    private final DatTourRepository datTourRepository;
    private final NguoiDungRepository nguoiDungRepository;
    private final DatPhongRepository datPhongRepository;
    private final SoKhachRepository soKhachRepository;
    private final GiaoDichSoKhachRepository giaoDichSoKhachRepository;
    private final NhatKyThongBaoRepository nhatKyThongBaoRepository;
    private final RestTemplate restTemplate;
    private final TourMapper tourMapper;

    @Value("${app.weather.api-key:}")
    private String weatherApiKey;

    @Value("${app.weather.base-url:https://api.openweathermap.org/data/2.5}")
    private String weatherBaseUrl;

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

    /**
     * UC15 — Dự báo thời tiết cho địa điểm tour.
     * Ưu tiên API daily 7 ngày; nếu gói API không hỗ trợ thì gộp dự báo 3 giờ/lần (5 ngày) theo ngày.
     * BR-TECH-05: timeout 3 giây (RestTemplateConfig). BR15-2 / BR-TECH-06: lỗi → errorMessage, không crash.
     */
    @Override
    @Transactional(readOnly = true)
    public WeatherResponse getWeatherForTour(String tourId) {
        Tour tour = findActiveTour(tourId);

        if (tour.getLatitude() == null || tour.getLongitude() == null) {
            return weatherError(tour, "Tour này chưa có tọa độ địa lý, không thể tải thời tiết.");
        }
        if (weatherApiKey == null || weatherApiKey.isBlank()) {
            return weatherError(tour, "Dữ liệu thời tiết tạm thời không khả dụng.");
        }

        String query = String.format("lat=%s&lon=%s&units=metric&lang=vi&appid=%s",
                tour.getLatitude().toPlainString(), tour.getLongitude().toPlainString(), weatherApiKey);
        try {
            @SuppressWarnings("unchecked")
            Map<String, Object> raw = restTemplate.getForObject(
                    weatherBaseUrl + "/forecast/daily?cnt=7&" + query, Map.class);
            return buildWeather(tour, parseDailyForecast(raw));
        } catch (Exception dailyEx) {
            log.debug("Daily forecast không khả dụng cho tour {}: {}", tourId, dailyEx.getMessage());
        }
        try {
            @SuppressWarnings("unchecked")
            Map<String, Object> raw = restTemplate.getForObject(
                    weatherBaseUrl + "/forecast?" + query, Map.class);
            return buildWeather(tour, parseThreeHourForecast(raw));
        } catch (Exception ex) {
            log.warn("Không thể tải dữ liệu thời tiết cho tour {}: {}", tourId, ex.getMessage());
            return weatherError(tour, "Dữ liệu thời tiết tạm thời không khả dụng, vui lòng thử lại sau.");
        }
    }

    // ─────────────────────────────────────────────────────────────────────
    // UC16: Đặt Tour du lịch
    // ─────────────────────────────────────────────────────────────────────

    @Override
    @Transactional
    public DatTourResponse datTour(DatTourRequest request, String username) {
        NguoiDung nguoiDung = findUser(username);

        // BR-BIZ-04: tài khoản chưa xác thực email không được đặt tour
        if (nguoiDung.getStatus() != UserStatus.ACTIVE) {
            throw error(HttpStatus.FORBIDDEN,
                    "Tài khoản chưa được kích hoạt/xác thực email nên chưa thể đặt tour.");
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

        // BR16-2: Charge to Room chỉ cho lượt lưu trú CHECKED_IN của chính khách
        DatPhong datPhong = null;
        SoKhach soKhach = null;
        boolean chargeToRoom = Boolean.TRUE.equals(request.getChargeToRoom());
        if (chargeToRoom) {
            datPhong = resolveCheckedInBooking(nguoiDung, request.getDatPhongId());
            soKhach = soKhachRepository.findByDatPhong_IdAndStatus(datPhong.getId(), OpenClosedStatus.OPEN)
                    .orElseThrow(() -> error(HttpStatus.BAD_REQUEST,
                            "Không tìm thấy hóa đơn lưu trú (folio) đang mở để ghi nợ"));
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
                .contactPhone(request.getContactPhone())
                .numParticipants(participants)
                .unitPrice(unitPrice)
                .chargeToRoom(chargeToRoom)
                .status(BookingStatus.CONFIRMED)
                .qrTicketCode(UUID.randomUUID().toString().replace("-", "").toUpperCase())
                .build();
        datTourRepository.saveAndFlush(datTour);

        BigDecimal totalAmount = unitPrice.multiply(BigDecimal.valueOf(participants));
        if (chargeToRoom) {
            giaoDichSoKhachRepository.insertFolioTransaction(
                    soKhach.getId(),
                    TransactionType.TOUR.name(),
                    Direction.DEBIT.name(),
                    totalAmount,
                    truncate("Tour " + tour.getName() + " - " + datTour.getBookingCode(), 255),
                    SourceRefType.TOUR_BOOKING.name(),
                    datTour.getId(),
                    LocalDate.now(VN_ZONE),
                    nguoiDung.getId());
        }

        queueTicketNotification(datTour, nguoiDung, tour, lich, totalAmount);

        log.info("Đặt tour thành công: bookingCode={}, lichId={}, user={}",
                datTour.getBookingCode(), lich.getId(), username);
        return toDatTourResponse(datTour);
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
        return datTourRepository.findByNguoiDungEmailOrderByCreatedAtDesc(username)
                .stream()
                .map(this::toDatTourResponse)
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
    public DatTourResponse huyDatTour(String bookingCode, String username) {
        DatTour datTour = findBookingByCode(bookingCode);
        if (!isOwner(datTour, username)) {
            throw error(HttpStatus.FORBIDDEN, "Bạn không có quyền hủy booking này");
        }
        if (!tourMapper.isBookable(datTour.getLichKhoiHanh())) {
            throw error(HttpStatus.BAD_REQUEST,
                    "Tour sắp khởi hành, vui lòng liên hệ quầy lễ tân để được hỗ trợ hủy");
        }
        cancelBooking(datTour, datTour.getNguoiDung().getId());
        log.info("Hủy tour: bookingCode={}, user={}", bookingCode, username);
        return toDatTourResponse(datTour);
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
        if (status == null || !TOUR_STATUSES.contains(status)) {
            throw error(HttpStatus.BAD_REQUEST, "Trạng thái không hợp lệ cho booking tour: " + status);
        }
        DatTour datTour = datTourRepository.findById(id)
                .orElseThrow(() -> error(HttpStatus.NOT_FOUND, "Không tìm thấy booking tour"));
        if (datTour.getStatus() == status) {
            return toDatTourResponse(datTour);
        }
        if (datTour.getStatus() == BookingStatus.CANCELLED) {
            throw error(HttpStatus.BAD_REQUEST, "Booking đã hủy, không thể đổi trạng thái");
        }
        if (status == BookingStatus.CANCELLED) {
            cancelBooking(datTour, null);
        } else {
            datTour.setStatus(status);
            datTourRepository.save(datTour);
        }
        return toDatTourResponse(datTour);
    }

    // ─────────────────────────────────────────────────────────────────────
    // Private helpers
    // ─────────────────────────────────────────────────────────────────────

    /** Hủy booking: hoàn chỗ + ghi dòng đối ứng vào folio nếu đã Charge to Room (folio append-only). */
    private void cancelBooking(DatTour datTour, String actorId) {
        if (datTour.getStatus() != BookingStatus.PENDING && datTour.getStatus() != BookingStatus.CONFIRMED) {
            throw error(HttpStatus.BAD_REQUEST, "Không thể hủy booking ở trạng thái: " + datTour.getStatus());
        }

        if (Boolean.TRUE.equals(datTour.getChargeToRoom()) && datTour.getDatPhong() != null
                && giaoDichSoKhachRepository.existsBySourceRefTypeAndSourceRefId(
                        SourceRefType.TOUR_BOOKING, datTour.getId())) {
            SoKhach soKhach = soKhachRepository
                    .findByDatPhong_IdAndStatus(datTour.getDatPhong().getId(), OpenClosedStatus.OPEN)
                    .orElseThrow(() -> error(HttpStatus.BAD_REQUEST,
                            "Folio lưu trú đã đóng, vui lòng liên hệ lễ tân để hoàn tiền tour"));
            giaoDichSoKhachRepository.insertFolioTransaction(
                    soKhach.getId(),
                    TransactionType.REFUND.name(),
                    Direction.CREDIT.name(),
                    datTour.getUnitPrice().multiply(BigDecimal.valueOf(datTour.getNumParticipants())),
                    truncate("Hủy tour - " + datTour.getBookingCode(), 255),
                    SourceRefType.TOUR_BOOKING.name(),
                    datTour.getId(),
                    LocalDate.now(VN_ZONE),
                    actorId);
        }

        lichKhoiHanhRepository.releaseSeats(datTour.getLichKhoiHanh().getId(), datTour.getNumParticipants());
        datTour.setStatus(BookingStatus.CANCELLED);
        datTour.setCancelledAt(LocalDateTime.now(VN_ZONE));
        datTourRepository.save(datTour);
    }

    private DatPhong resolveCheckedInBooking(NguoiDung nguoiDung, String datPhongId) {
        Optional<DatPhong> datPhong = datPhongId != null && !datPhongId.isBlank()
                ? datPhongRepository.findByIdAndStatusAndNguoiDung_Id(datPhongId, BookingStatus.CHECKED_IN, nguoiDung.getId())
                : datPhongRepository.findFirstByNguoiDung_IdAndStatusOrderByCheckInDateDesc(nguoiDung.getId(), BookingStatus.CHECKED_IN);
        return datPhong.orElseThrow(() -> error(HttpStatus.BAD_REQUEST,
                "Chỉ có thể ghi nợ vào phòng khi bạn đang lưu trú (CHECKED_IN)"));
    }

    /**
     * BR-BIZ-33: ghi nhận yêu cầu gửi QR vé qua Email vào nhat_ky_thong_bao (QUEUED).
     * Việc gửi thực tế do Email/SMS provider đảm nhận; lỗi ghi log không làm hỏng booking.
     */
    private void queueTicketNotification(DatTour datTour, NguoiDung nguoiDung, Tour tour,
                                         LichKhoiHanhTour lich, BigDecimal totalAmount) {
        String payload = "{"
                + "\"bookingCode\":\"" + json(datTour.getBookingCode()) + "\","
                + "\"tourName\":\"" + json(tour.getName()) + "\","
                + "\"departureDate\":\"" + lich.getDepartureDate() + "\","
                + "\"departureTime\":" + (lich.getDepartureTime() != null ? "\"" + lich.getDepartureTime() + "\"" : "null") + ","
                + "\"participants\":" + datTour.getNumParticipants() + ","
                + "\"totalAmount\":" + totalAmount.toPlainString() + ","
                + "\"qrPayload\":\"" + json(tourMapper.buildQrPayload(datTour)) + "\""
                + "}";
        nhatKyThongBaoRepository.save(NhatKyThongBao.builder()
                .channel("EMAIL")
                .templateCode("TOUR_TICKET_QR")
                .recipient(nguoiDung.getEmail())
                .subject(truncate("Vé tour " + tour.getName() + " - " + datTour.getBookingCode(), 200))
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
        return tourMapper.toTourResponse(tour, departures);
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

    private static String json(String value) {
        return value == null ? "" : value.replace("\\", "\\\\").replace("\"", "\\\"");
    }

    // ── Weather parsing ───────────────────────────────────────────────────

    private WeatherResponse weatherError(Tour tour, String message) {
        return WeatherResponse.builder()
                .location(tour.getMeetingPoint())
                .latitude(tour.getLatitude() != null ? tour.getLatitude().doubleValue() : null)
                .longitude(tour.getLongitude() != null ? tour.getLongitude().doubleValue() : null)
                .errorMessage(message)
                .build();
    }

    private WeatherResponse buildWeather(Tour tour, List<WeatherResponse.DailyForecast> forecasts) {
        if (forecasts.isEmpty()) {
            return weatherError(tour, "Dữ liệu thời tiết tạm thời không khả dụng.");
        }
        return WeatherResponse.builder()
                .location(tour.getMeetingPoint())
                .latitude(tour.getLatitude().doubleValue())
                .longitude(tour.getLongitude().doubleValue())
                .forecast(forecasts)
                .build();
    }

    /** /forecast/daily: mỗi phần tử là 1 ngày (temp.min/max, speed, humidity). */
    @SuppressWarnings("unchecked")
    private List<WeatherResponse.DailyForecast> parseDailyForecast(Map<String, Object> raw) {
        List<WeatherResponse.DailyForecast> result = new ArrayList<>();
        List<Map<String, Object>> list = raw != null ? (List<Map<String, Object>>) raw.get("list") : null;
        if (list == null) return result;

        for (Map<String, Object> item : list) {
            Map<String, Object> temp = (Map<String, Object>) item.get("temp");
            Map<String, Object> weather = firstWeather(item);
            double wind = number(item.get("speed"), 0);
            result.add(WeatherResponse.DailyForecast.builder()
                    .date(toDate(item.get("dt")))
                    .description((String) weather.getOrDefault("description", ""))
                    .icon((String) weather.getOrDefault("icon", ""))
                    .tempMin(temp != null ? number(temp.get("min"), 0) : null)
                    .tempMax(temp != null ? number(temp.get("max"), 0) : null)
                    .humidity(item.containsKey("humidity") ? number(item.get("humidity"), 0) : null)
                    .windSpeed(wind)
                    .warning(weatherWarning(wind, (String) weather.get("main")))
                    .build());
        }
        return result;
    }

    /** /forecast (gói miễn phí): 3 giờ/lần trong 5 ngày → gộp theo ngày. */
    @SuppressWarnings("unchecked")
    private List<WeatherResponse.DailyForecast> parseThreeHourForecast(Map<String, Object> raw) {
        List<Map<String, Object>> list = raw != null ? (List<Map<String, Object>>) raw.get("list") : null;
        if (list == null) return new ArrayList<>();

        Map<String, List<Map<String, Object>>> byDay = new LinkedHashMap<>();
        for (Map<String, Object> item : list) {
            byDay.computeIfAbsent(toDate(item.get("dt")), k -> new ArrayList<>()).add(item);
        }

        List<WeatherResponse.DailyForecast> result = new ArrayList<>();
        byDay.forEach((date, items) -> {
            double min = Double.MAX_VALUE, max = -Double.MAX_VALUE, humidity = 0, wind = 0;
            Map<String, Object> representative = items.get(items.size() / 2);
            for (Map<String, Object> item : items) {
                Map<String, Object> main = (Map<String, Object>) item.getOrDefault("main", Map.of());
                Map<String, Object> windMap = (Map<String, Object>) item.getOrDefault("wind", Map.of());
                min = Math.min(min, number(main.get("temp_min"), min));
                max = Math.max(max, number(main.get("temp_max"), max));
                humidity += number(main.get("humidity"), 0);
                wind = Math.max(wind, number(windMap.get("speed"), 0));
            }
            Map<String, Object> weather = firstWeather(representative);
            result.add(WeatherResponse.DailyForecast.builder()
                    .date(date)
                    .description((String) weather.getOrDefault("description", ""))
                    .icon((String) weather.getOrDefault("icon", ""))
                    .tempMin(min == Double.MAX_VALUE ? null : min)
                    .tempMax(max == -Double.MAX_VALUE ? null : max)
                    .humidity(Math.round(humidity / items.size() * 10) / 10.0)
                    .windSpeed(wind)
                    .warning(weatherWarning(wind, (String) weather.get("main")))
                    .build());
        });
        return result;
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> firstWeather(Map<String, Object> item) {
        List<Map<String, Object>> weatherList = (List<Map<String, Object>>) item.get("weather");
        return weatherList != null && !weatherList.isEmpty() ? weatherList.get(0) : Map.of();
    }

    /** Cảnh báo thời tiết xấu cho hoạt động ngoài trời (hỗ trợ BR-LEGAL-16). */
    private static String weatherWarning(double windSpeed, String main) {
        if (windSpeed > 15) {
            return "Gió mạnh (" + windSpeed + " m/s) — cần thận trọng khi tham gia hoạt động ngoài trời";
        }
        if ("Thunderstorm".equalsIgnoreCase(main)) {
            return "Có dông — tour ngoài trời có thể bị điều chỉnh lịch trình";
        }
        return null;
    }

    private static String toDate(Object epochSeconds) {
        long dt = epochSeconds instanceof Number n ? n.longValue() : 0;
        return dt > 0 ? Instant.ofEpochSecond(dt).atZone(VN_ZONE).toLocalDate().toString() : "";
    }

    private static double number(Object value, double fallback) {
        return value instanceof Number n ? n.doubleValue() : fallback;
    }
}
