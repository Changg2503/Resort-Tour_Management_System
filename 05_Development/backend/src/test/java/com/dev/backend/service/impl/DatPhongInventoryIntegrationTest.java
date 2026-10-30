package com.dev.backend.service.impl;

import com.dev.backend.BackendApplication;
import com.dev.backend.constant.enums.BookingStatus;
import com.dev.backend.constant.enums.OccupancyStatus;
import com.dev.backend.constant.enums.ServiceStatus;
import com.dev.backend.dto.request.CheckInRequest;
import com.dev.backend.dto.request.DatPhongCreateRequest;
import com.dev.backend.dto.request.PhongTrangThaiRequest;
import com.dev.backend.dto.response.DatPhongResponse;
import com.dev.backend.dto.response.HangPhongAvailabilityProjection;
import com.dev.backend.entity.HangPhong;
import com.dev.backend.entity.HangPhongNgayId;
import com.dev.backend.entity.Phong;
import com.dev.backend.entity.TonKhoPhong;
import com.dev.backend.exception.customize.CommonException;
import com.dev.backend.repository.DatPhongRepository;
import com.dev.backend.repository.HangPhongRepository;
import com.dev.backend.repository.PhongRepository;
import com.dev.backend.repository.TonKhoPhongRepository;
import com.dev.backend.service.DatPhongService;
import com.dev.backend.service.PhongService;
import io.github.cdimascio.dotenv.Dotenv;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpStatus;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * @trace UC07, UC08 | BR-BIZ-11, BR-BIZ-12
 * Quản trị tồn kho phòng: giữ chỗ nguyên tử theo số lượng, chặn đặt quá số phòng trống, trả phòng đúng số lượng.
 * Chạy trên MySQL local thật (SQL tồn kho là native MySQL: INSERT IGNORE, WITH RECURSIVE, GREATEST).
 * Mỗi test tạo hạng phòng riêng với số phòng biết trước, @Transactional rollback nên không để lại dữ liệu.
 */
@SpringBootTest(
        classes = BackendApplication.class,
        webEnvironment = SpringBootTest.WebEnvironment.NONE,
        properties = "spring.task.scheduling.enabled=false")
@Transactional
class DatPhongInventoryIntegrationTest {

    /** Hạng phòng test có 2 phòng đang kinh doanh + 1 phòng ngừng kinh doanh (không được tính vào tồn kho). */
    private static final int ROOMS_IN_SERVICE = 2;

    private final LocalDate checkIn = LocalDate.now().plusDays(10);
    private final LocalDate checkOut = checkIn.plusDays(2);   // 2 đêm: checkIn, checkIn+1

    @Autowired
    private DatPhongService datPhongService;
    @Autowired
    private TonKhoPhongRepository tonKhoPhongRepository;
    @Autowired
    private HangPhongRepository hangPhongRepository;
    @Autowired
    private PhongRepository phongRepository;
    @Autowired
    private DatPhongRepository datPhongRepository;
    @Autowired
    private PhongService phongService;

    @PersistenceContext
    private EntityManager entityManager;

    private HangPhong deluxe;
    private HangPhong suite;
    /** Phòng vật lý theo hạng: 2 phòng đầu IN_SERVICE, phòng cuối OUT_OF_SERVICE */
    private final Map<String, List<Phong>> roomsByHangPhong = new HashMap<>();

    @DynamicPropertySource
    static void databaseProperties(DynamicPropertyRegistry registry) {
        Dotenv dotenv = Dotenv.configure().ignoreIfMissing().load();
        String username = dotenv.get("DB_USERNAME");
        String password = dotenv.get("DB_PASSWORD");
        if (username != null) {
            registry.add("spring.datasource.username", () -> username);
        }
        if (password != null) {
            registry.add("spring.datasource.password", () -> password);
        }
    }

    @BeforeEach
    void setUp() {
        deluxe = createHangPhongWithRooms("Deluxe test", ROOMS_IN_SERVICE);
        suite = createHangPhongWithRooms("Suite test", ROOMS_IN_SERVICE);
    }

    /* ========================== Repository: SQL tồn kho ========================== */

    @Test
    @DisplayName("Khởi tạo tồn kho: allotment = số phòng IN_SERVICE, bỏ qua phòng ngừng kinh doanh")
    void khoiTaoNeuThieu_allotmentChiDemPhongDangKinhDoanh() {
        int created = tonKhoPhongRepository.khoiTaoNeuThieu(deluxe.getId(), checkIn, checkOut);

        assertThat(created).isEqualTo(2);
        assertThat(allotment(deluxe, checkIn)).isEqualTo(ROOMS_IN_SERVICE);
        assertThat(allotment(deluxe, checkIn.plusDays(1))).isEqualTo(ROOMS_IN_SERVICE);
    }

    @Test
    @DisplayName("Giữ đúng bằng số phòng trống: giữ được đủ mọi đêm")
    void giuChoSoLuong_bangSoPhongTrong_thanhCong() {
        tonKhoPhongRepository.khoiTaoNeuThieu(deluxe.getId(), checkIn, checkOut);

        int nightsHeld = tonKhoPhongRepository.giuChoSoLuong(deluxe.getId(), checkIn, checkOut, ROOMS_IN_SERVICE);

        assertThat(nightsHeld).isEqualTo(2);
        assertThat(sold(deluxe, checkIn)).isEqualTo(ROOMS_IN_SERVICE);
        assertThat(sold(deluxe, checkIn.plusDays(1))).isEqualTo(ROOMS_IN_SERVICE);
    }

    @Test
    @DisplayName("Giữ vượt số phòng trống: không đêm nào bị trừ, sold giữ nguyên")
    void giuChoSoLuong_vuotSoPhongTrong_khongTruDem() {
        tonKhoPhongRepository.khoiTaoNeuThieu(deluxe.getId(), checkIn, checkOut);

        int nightsHeld = tonKhoPhongRepository.giuChoSoLuong(deluxe.getId(), checkIn, checkOut, ROOMS_IN_SERVICE + 1);

        assertThat(nightsHeld).isZero();
        assertThat(sold(deluxe, checkIn)).isZero();
        assertThat(sold(deluxe, checkIn.plusDays(1))).isZero();
    }

    @Test
    @DisplayName("Chỉ 1 đêm hết phòng: số đêm giữ được < số đêm cần -> service sẽ báo hết phòng")
    void giuChoSoLuong_motDemHetPhong_traVeItHonSoDem() {
        tonKhoPhongRepository.khoiTaoNeuThieu(deluxe.getId(), checkIn, checkOut);
        // Đêm thứ 2 đã bán hết
        tonKhoPhongRepository.giuChoSoLuong(deluxe.getId(), checkIn.plusDays(1), checkOut, ROOMS_IN_SERVICE);

        int nightsHeld = tonKhoPhongRepository.giuChoSoLuong(deluxe.getId(), checkIn, checkOut, 1);

        assertThat(nightsHeld).isEqualTo(1);
    }

    @Test
    @DisplayName("Trả phòng nhiều hơn số đã bán: sold không bao giờ âm")
    void traChoSoLuong_khongXuongDuoiKhong() {
        tonKhoPhongRepository.khoiTaoNeuThieu(deluxe.getId(), checkIn, checkOut);
        tonKhoPhongRepository.giuChoSoLuong(deluxe.getId(), checkIn, checkOut, 1);

        tonKhoPhongRepository.traChoSoLuong(deluxe.getId(), checkIn, checkOut, 5);

        assertThat(sold(deluxe, checkIn)).isZero();
    }

    @Test
    @DisplayName("Số phòng trống theo dải ngày = MIN(allotment - sold) của các đêm; chưa có tồn kho -> số phòng IN_SERVICE")
    void findAvailabilityByRange_layDemItPhongNhat() {
        tonKhoPhongRepository.khoiTaoNeuThieu(deluxe.getId(), checkIn, checkOut);
        tonKhoPhongRepository.giuChoSoLuong(deluxe.getId(), checkIn.plusDays(1), checkOut, 1);

        List<HangPhongAvailabilityProjection> result = tonKhoPhongRepository.findAvailabilityByRange(
                List.of(deluxe.getId(), suite.getId()), checkIn, checkOut);

        assertThat(availability(result, deluxe)).isEqualTo(1L);              // đêm 2 chỉ còn 1
        assertThat(availability(result, suite)).isEqualTo((long) ROOMS_IN_SERVICE); // chưa có dòng tồn kho
    }

    /* ======================= Service: luồng đặt phòng thật ======================= */

    @Test
    @DisplayName("Đặt đúng số phòng trống: tạo đơn PENDING, tồn kho trừ đủ")
    void taoDatPhong_dungSoPhongTrong_thanhCong() {
        DatPhongResponse booking = datPhongService.taoDatPhongTaiQuay(
                request(deluxe, deluxe), null);

        assertThat(booking.getStatus()).isEqualTo(BookingStatus.PENDING);
        assertThat(sold(deluxe, checkIn)).isEqualTo(2);
        assertThat(sold(deluxe, checkIn.plusDays(1))).isEqualTo(2);
    }

    @Test
    @DisplayName("Đặt quá số phòng trống trong 1 đơn: 409 CONFLICT, báo rõ hạng phòng thiếu")
    void taoDatPhong_motDonVuotSoPhong_conflict() {
        assertThatThrownBy(() -> datPhongService.taoDatPhongTaiQuay(
                request(deluxe, deluxe, deluxe), null))
                .isInstanceOf(CommonException.class)
                .satisfies(error -> assertThat(((CommonException) error).getHttpStatus()).isEqualTo(HttpStatus.CONFLICT))
                .hasMessageContaining(deluxe.getName())
                .hasMessageContaining("không đủ 3 phòng trống");
        assertThat(sold(deluxe, checkIn)).isZero();
    }

    @Test
    @DisplayName("Đơn thứ 2 đặt khi đã hết phòng: 409 CONFLICT (chống double booking)")
    void taoDatPhong_donSauKhiHetPhong_conflict() {
        datPhongService.taoDatPhongTaiQuay(request(deluxe, deluxe), null);

        assertThatThrownBy(() -> datPhongService.taoDatPhongTaiQuay(request(deluxe), null))
                .isInstanceOf(CommonException.class)
                .satisfies(error -> assertThat(((CommonException) error).getHttpStatus()).isEqualTo(HttpStatus.CONFLICT));
        assertThat(sold(deluxe, checkIn)).isEqualTo(2);
    }

    @Test
    @DisplayName("Đơn mới chỉ trùng 1 đêm đã hết phòng: vẫn bị chặn")
    void taoDatPhong_trungMotDemHetPhong_conflict() {
        DatPhongCreateRequest firstNightOnly = request(deluxe, deluxe);
        firstNightOnly.setCheckOutDate(checkIn.plusDays(1));
        datPhongService.taoDatPhongTaiQuay(firstNightOnly, null);

        assertThatThrownBy(() -> datPhongService.taoDatPhongTaiQuay(request(deluxe), null))
                .isInstanceOf(CommonException.class)
                .satisfies(error -> assertThat(((CommonException) error).getHttpStatus()).isEqualTo(HttpStatus.CONFLICT));
    }

    @Test
    @DisplayName("1 đơn nhiều hạng phòng: mỗi hạng trừ đúng số lượng của nó")
    void taoDatPhong_nhieuHangPhong_truDungTungHang() {
        datPhongService.taoDatPhongTaiQuay(request(deluxe, deluxe, suite), null);

        assertThat(sold(deluxe, checkIn)).isEqualTo(2);
        assertThat(sold(suite, checkIn)).isEqualTo(1);
    }

    @Test
    @DisplayName("Đơn quá hạn thanh toán bị hủy: trả lại TOÀN BỘ phòng đã giữ, không chỉ 1 phòng")
    void huyDoQuaHanThanhToan_traLaiDuSoPhong() {
        DatPhongResponse booking = datPhongService.taoDatPhongTaiQuay(request(deluxe, deluxe, suite), null);
        // Chi tiết đơn được lưu riêng -> clear để lần đọc sau nạp lại details từ DB như khi scheduler chạy
        entityManager.flush();
        entityManager.clear();

        datPhongService.huyDoQuaHanThanhToan(booking.getId());

        assertThat(datPhongRepository.findById(booking.getId()).orElseThrow().getStatus())
                .isEqualTo(BookingStatus.CANCELLED);
        assertThat(sold(deluxe, checkIn)).isZero();
        assertThat(sold(deluxe, checkIn.plusDays(1))).isZero();
        assertThat(sold(suite, checkIn)).isZero();
    }

    @Test
    @DisplayName("Hủy xong thì đặt lại được ngay số phòng vừa trả")
    void huyDoQuaHanThanhToan_xongDatLaiDuoc() {
        DatPhongResponse booking = datPhongService.taoDatPhongTaiQuay(request(deluxe, deluxe), null);
        entityManager.flush();
        entityManager.clear();
        datPhongService.huyDoQuaHanThanhToan(booking.getId());

        DatPhongResponse rebooked = datPhongService.taoDatPhongTaiQuay(request(deluxe, deluxe), null);

        assertThat(rebooked.getStatus()).isEqualTo(BookingStatus.PENDING);
        assertThat(sold(deluxe, checkIn)).isEqualTo(2);
    }

    /* ============ Phòng hỏng / ngừng hoạt động (BR-BIZ-21, BR-BIZ-22) ============ */

    @Test
    @DisplayName("Cho 1 phòng ngừng hoạt động: allotment giảm theo, đặt 2 phòng bị chặn 409")
    void ngungHoatDongPhong_giamAllotment_chanDatQua() {
        tonKhoPhongRepository.khoiTaoNeuThieu(deluxe.getId(), checkIn, checkOut);

        phongService.updateTrangThai(inServiceRoom(deluxe, 0).getId(),
                PhongTrangThaiRequest.builder().serviceStatus(ServiceStatus.OUT_OF_SERVICE).build());

        assertThat(allotment(deluxe, checkIn)).isEqualTo(1);
        assertThatThrownBy(() -> datPhongService.taoDatPhongTaiQuay(request(deluxe, deluxe), null))
                .isInstanceOf(CommonException.class)
                .satisfies(error -> assertThat(((CommonException) error).getHttpStatus()).isEqualTo(HttpStatus.CONFLICT));
    }

    @Test
    @DisplayName("Phòng hỏng hóc cũng bị trừ khỏi số phòng bán được; sửa xong thì bán lại được")
    void hongHocPhong_giamAllotment_suaXongTangLai() {
        tonKhoPhongRepository.khoiTaoNeuThieu(deluxe.getId(), checkIn, checkOut);
        String roomId = inServiceRoom(deluxe, 0).getId();

        phongService.updateTrangThai(roomId,
                PhongTrangThaiRequest.builder().serviceStatus(ServiceStatus.OUT_OF_ORDER).build());
        assertThat(allotment(deluxe, checkIn)).isEqualTo(1);

        phongService.updateTrangThai(roomId,
                PhongTrangThaiRequest.builder().serviceStatus(ServiceStatus.IN_SERVICE).build());
        assertThat(allotment(deluxe, checkIn)).isEqualTo(2);
    }

    @Test
    @DisplayName("Ngừng hoạt động khi đã bán hết: allotment không xuống dưới sold, cảnh báo đã bán vượt")
    void ngungHoatDongPhong_daBanHet_canhBaoVuotSoPhong() {
        datPhongService.taoDatPhongTaiQuay(request(deluxe, deluxe), null);

        var response = phongService.updateTrangThai(inServiceRoom(deluxe, 0).getId(),
                PhongTrangThaiRequest.builder().serviceStatus(ServiceStatus.OUT_OF_SERVICE).build());

        assertThat(allotment(deluxe, checkIn)).isEqualTo(2);   // giữ nguyên = sold, không vi phạm CHECK
        assertThat(response.getMsg()).contains("bán vượt số phòng đang hoạt động ở 2 đêm");
    }

    @Test
    @DisplayName("Check-in vào phòng đã ngừng hoạt động: bị từ chối")
    void checkIn_phongNgungHoatDong_biTuChoi() {
        DatPhongResponse booking = checkInTodayBooking();
        Phong outOfService = roomsByHangPhong.get(deluxe.getId()).get(ROOMS_IN_SERVICE);

        assertThatThrownBy(() -> datPhongService.checkInLuuTru(booking.getId(), checkInRequest(booking, outOfService)))
                .isInstanceOf(CommonException.class)
                .hasMessageContaining("đã ngừng hoạt động");
    }

    @Test
    @DisplayName("Check-in vào phòng đang có khách: bị từ chối")
    void checkIn_phongDangCoKhach_biTuChoi() {
        Phong occupied = inServiceRoom(deluxe, 0);
        occupied.setOccupancyStatus(OccupancyStatus.OCCUPIED);
        phongRepository.saveAndFlush(occupied);
        DatPhongResponse booking = checkInTodayBooking();

        assertThatThrownBy(() -> datPhongService.checkInLuuTru(booking.getId(), checkInRequest(booking, occupied)))
                .isInstanceOf(CommonException.class)
                .hasMessageContaining("đang có khách");
    }

    /* ================================== Helpers ================================== */

    private Phong inServiceRoom(HangPhong hangPhong, int index) {
        return roomsByHangPhong.get(hangPhong.getId()).get(index);
    }

    /** Đơn 1 phòng nhận phòng hôm nay — check-in chỉ được phép từ ngày nhận phòng. */
    private DatPhongResponse checkInTodayBooking() {
        DatPhongCreateRequest request = request(deluxe);
        request.setCheckInDate(LocalDate.now());
        request.setCheckOutDate(LocalDate.now().plusDays(1));
        return datPhongService.taoDatPhongTaiQuay(request, null);
    }

    private CheckInRequest checkInRequest(DatPhongResponse booking, Phong phong) {
        CheckInRequest request = new CheckInRequest();
        request.setChiTietDatPhongId(booking.getChiTietDatPhongId());
        request.setPhongId(phong.getId());
        request.setContactIdNumber("001094008899");
        return request;
    }

    private HangPhong createHangPhongWithRooms(String name, int roomsInService) {
        String suffix = UUID.randomUUID().toString().substring(0, 6).toUpperCase();
        HangPhong hangPhong = hangPhongRepository.saveAndFlush(HangPhong.builder()
                .code("T" + suffix)
                .name(name + " " + suffix)
                .basePrice(new BigDecimal("1000000"))
                .build());
        List<Phong> rooms = new ArrayList<>();
        for (int index = 0; index < roomsInService; index++) {
            rooms.add(phongRepository.save(room(hangPhong, suffix + index, ServiceStatus.IN_SERVICE)));
        }
        rooms.add(phongRepository.saveAndFlush(room(hangPhong, suffix + "X", ServiceStatus.OUT_OF_SERVICE)));
        roomsByHangPhong.put(hangPhong.getId(), rooms);
        return hangPhong;
    }

    private Phong room(HangPhong hangPhong, String roomNumber, ServiceStatus serviceStatus) {
        return Phong.builder()
                .hangPhong(hangPhong)
                .roomNumber(roomNumber)
                .floorNo(9)
                .serviceStatus(serviceStatus)
                .build();
    }

    /** Đơn đặt tại quầy, mỗi phần tử = 1 phòng của hạng đó. */
    private DatPhongCreateRequest request(HangPhong... rooms) {
        List<String> hangPhongIds = Arrays.stream(rooms).map(HangPhong::getId).toList();
        DatPhongCreateRequest request = new DatPhongCreateRequest();
        request.setHangPhongId(hangPhongIds.get(0));
        request.setHangPhongIds(hangPhongIds);
        request.setContactName("Khach Test Ton Kho");
        request.setContactPhone("0912345678");
        request.setCheckInDate(checkIn);
        request.setCheckOutDate(checkOut);
        request.setNumAdults(1);
        request.setNumChildren(0);
        return request;
    }

    /** Đọc lại từ DB — UPDATE native không đi qua persistence context nên phải clear trước. */
    private int sold(HangPhong hangPhong, LocalDate date) {
        entityManager.flush();
        entityManager.clear();
        return tonKhoPhongRepository.findById(new HangPhongNgayId(hangPhong.getId(), date))
                .map(TonKhoPhong::getSold)
                .orElse(0);
    }

    private int allotment(HangPhong hangPhong, LocalDate date) {
        entityManager.clear();
        return tonKhoPhongRepository.findById(new HangPhongNgayId(hangPhong.getId(), date))
                .orElseThrow()
                .getAllotment();
    }

    private Long availability(List<HangPhongAvailabilityProjection> result, HangPhong hangPhong) {
        return result.stream()
                .filter(row -> row.getHangPhongId().equals(hangPhong.getId()))
                .map(HangPhongAvailabilityProjection::getSoPhongTrong)
                .findFirst()
                .orElse(null);
    }
}
