package com.dev.backend.controller;

import com.dev.backend.constant.enums.BookingStatus;
import com.dev.backend.dto.request.DatTourRequest;
import com.dev.backend.dto.request.GhiChuDiemDanhRequest;
import com.dev.backend.dto.request.TourSearchRequest;
import com.dev.backend.dto.response.BaseResponsePaging;
import com.dev.backend.dto.response.DatTourResponse;
import com.dev.backend.dto.response.PhongLuuTruResponse;
import com.dev.backend.dto.response.TourResponse;
import com.dev.backend.service.TourService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Set;

@RestController
@RequiredArgsConstructor
@Tag(name = "Tour", description = "UC15 Duyet tour, UC16 Dat tour")
public class TourController {

    private static final Set<String> STAFF_ROLES = Set.of(
            "ROLE_ADMIN", "ROLE_MANAGER", "ROLE_RECEPTIONIST", "ROLE_TOUR_GUIDE");

    private final TourService tourService;

    // ─────────────────────────────────────────────────────────────────────
    // UC15: Duyệt Tour & Xem Thời tiết/Bản đồ (Public)
    // ─────────────────────────────────────────────────────────────────────

    /**
     * GET /api/tours — Danh sách tour active, hỗ trợ lọc keyword/giá.
     * Không cần đăng nhập (Guest cũng xem được — UC15).
     */
    @GetMapping("/api/tours")
    @Operation(summary = "UC15 - Danh sach tour dang mo ban")
    public ResponseEntity<BaseResponsePaging<TourResponse>> getDanhSachTour(
            @ModelAttribute TourSearchRequest request) {
        return ResponseEntity.ok(tourService.getDanhSachTour(request));
    }

    /**
     * GET /api/tours/{id} — Chi tiết tour kèm lịch khởi hành còn chỗ.
     * Trả đủ safetyWarning + insuranceInfo + refundPolicy (BR-LEGAL-16, 18).
     */
    @GetMapping("/api/tours/{id}")
    @Operation(summary = "UC15 - Chi tiet tour, lich khoi hanh con cho")
    public ResponseEntity<TourResponse> getChiTietTour(@PathVariable String id) {
        return ResponseEntity.ok(tourService.getChiTietTour(id));
    }

    // ─────────────────────────────────────────────────────────────────────
    // UC16: Đặt Tour du lịch (hỗ trợ cả khách vãng lai)
    // ─────────────────────────────────────────────────────────────────────

    /**
     * POST /api/dat-tour — Đặt tour.
     * - Kiểm tra refundPolicyAcknowledged = true (BR-LEGAL-18)
     * - Trừ chỗ nguyên tử chống over-booking (BR-BIZ-31)
     * - Kiểm tra capacity (BR-LEGAL-19), thời điểm khởi hành (BR-BIZ-32)
     * - Ngăn đặt trùng lịch khởi hành đã có booking PENDING/CONFIRMED
     * - Hỗ trợ Charge to Room nếu đang CHECKED_IN (BR16-2)
     */
    @PostMapping("/api/dat-tour")
    @Operation(summary = "UC16 - Dat tour")
    public ResponseEntity<DatTourResponse> datTour(
            @Valid @RequestBody DatTourRequest request,
            Authentication authentication) {
        String username = authentication != null && !"anonymousUser".equals(authentication.getName())
                ? authentication.getName() : null;
        return ResponseEntity.ok(tourService.datTour(request, username));
    }

    /**
     * GET /api/dat-tour/phong-luu-tru — Lượt lưu trú CHECKED_IN để chọn Charge to Room.
     * Trả 204 nếu khách không đang lưu trú.
     */
    @GetMapping("/api/dat-tour/phong-luu-tru")
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "UC16 - Luot luu tru CHECKED_IN cua khach (Charge to Room)")
    public ResponseEntity<PhongLuuTruResponse> getPhongDangLuuTru(Authentication authentication) {
        PhongLuuTruResponse room = tourService.getPhongDangLuuTru(authentication.getName());
        return room != null ? ResponseEntity.ok(room) : ResponseEntity.noContent().build();
    }

    /**
     * GET /api/dat-tour/my-bookings — Danh sách booking tour của tôi.
     */
    @GetMapping("/api/dat-tour/my-bookings")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<List<DatTourResponse>> getBookingCuaToi(Authentication authentication) {
        return ResponseEntity.ok(tourService.getBookingCuaToi(authentication.getName()));
    }

    // ─────────────────────────────────────────────────────────────────────
    // Admin / Manager endpoints
    // ─────────────────────────────────────────────────────────────────────

    /**
     * GET /api/dat-tour/admin/all — Tất cả booking tour (Admin/Manager).
     */
    @GetMapping("/api/dat-tour/admin/all")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public ResponseEntity<BaseResponsePaging<DatTourResponse>> getAllBookings(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ResponseEntity.ok(tourService.getAllBookings(page, size));
    }

    /**
     * PUT /api/dat-tour/admin/{id}/status
     * Admin/Manager xác nhận (CONFIRMED) hoặc hủy (CANCELLED) booking.
     * KHÔNG thể đặt COMPLETED / NO_SHOW — đó là quyền của Hướng dẫn viên.
     */
    @PutMapping("/api/dat-tour/admin/{id}/status")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public ResponseEntity<DatTourResponse> adminCapNhatTrangThai(
            @PathVariable String id,
            @RequestParam BookingStatus status) {
        return ResponseEntity.ok(tourService.adminCapNhatTrangThai(id, status));
    }

    // ─────────────────────────────────────────────────────────────────────
    // Hướng dẫn viên (TOUR_GUIDE) endpoints
    // ─────────────────────────────────────────────────────────────────────

    @GetMapping("/api/guide/my-departures")
    @PreAuthorize("hasRole('TOUR_GUIDE')")
    @Operation(summary = "Lấy danh sách chuyến đi được phân công trong ngày cho HDV")
    public ResponseEntity<List<com.dev.backend.dto.response.LichKhoiHanhResponse>> getMyDepartures(
            @RequestParam(required = false) java.time.LocalDate date,
            Authentication authentication) {
        if (date == null) {
            date = java.time.LocalDate.now(java.time.ZoneId.of("Asia/Ho_Chi_Minh"));
        }
        return ResponseEntity.ok(tourService.getMyAssignedTours(authentication.getName(), date));
    }

    @GetMapping("/api/guide/my-departures/upcoming")
    @PreAuthorize("hasRole('TOUR_GUIDE')")
    @Operation(summary = "UC17 - Cac chuyen duoc phan cong tu hom nay den N ngay toi (toi da 90)")
    public ResponseEntity<List<com.dev.backend.dto.response.LichKhoiHanhResponse>> getMyUpcomingDepartures(
            @RequestParam(defaultValue = "30") int days,
            Authentication authentication) {
        return ResponseEntity.ok(tourService.getMyUpcomingTours(authentication.getName(), days));
    }

    @GetMapping("/api/guide/departures/{id}/manifest")
    @PreAuthorize("hasRole('TOUR_GUIDE')")
    @Operation(summary = "Lấy danh sách khách (Manifest) của 1 chuyến đi (chỉ HDV được phân công mới xem được)")
    public ResponseEntity<List<DatTourResponse>> getTourManifest(
            @PathVariable String id,
            Authentication authentication) {
        return ResponseEntity.ok(tourService.getTourManifest(id, authentication.getName()));
    }

    /**
     * PUT /api/dat-tour/{id}/guide-update?status=COMPLETED|NO_SHOW
     * UC17 — HDV điểm danh: Có mặt (COMPLETED) / Vắng mặt (NO_SHOW).
     * Được đổi qua lại cho tới khi đóng danh sách điểm danh; chỉ HDV được phân công (BR-BIZ-34).
     */
    @PutMapping("/api/dat-tour/{id}/guide-update")
    @PreAuthorize("hasRole('TOUR_GUIDE')")
    @Operation(summary = "UC17 - HDV diem danh: Co mat (COMPLETED) / Vang mat (NO_SHOW)")
    public ResponseEntity<DatTourResponse> guideCapNhatKetQua(
            @PathVariable String id,
            @RequestParam BookingStatus status,
            Authentication authentication) {
        return ResponseEntity.ok(
                tourService.huongDanVienCapNhatTrangThai(id, status, authentication.getName()));
    }

    /**
     * PUT /api/dat-tour/{id}/participants/{participantId}/attendance?status=PRESENT|ABSENT
     * UC17 — HDV điểm danh từng người tham gia; trạng thái đơn tự cập nhật theo cả đoàn.
     */
    @PutMapping("/api/dat-tour/{id}/participants/{participantId}/attendance")
    @PreAuthorize("hasRole('TOUR_GUIDE')")
    @Operation(summary = "UC17 - HDV diem danh tung nguoi tham gia: PRESENT / ABSENT")
    public ResponseEntity<DatTourResponse> diemDanhKhachThamGia(
            @PathVariable String id,
            @PathVariable String participantId,
            @RequestParam com.dev.backend.constant.enums.ParticipantAttendance status,
            Authentication authentication) {
        return ResponseEntity.ok(
                tourService.diemDanhKhachThamGia(id, participantId, status, authentication.getName()));
    }

    /**
     * PUT /api/dat-tour/{id}/attendance-note
     * UC17 — HDV ghi chú điểm danh cho một đơn (tối đa 500 ký tự), chỉ khi danh sách chưa đóng.
     */
    @PutMapping("/api/dat-tour/{id}/attendance-note")
    @PreAuthorize("hasRole('TOUR_GUIDE')")
    @Operation(summary = "UC17 - HDV ghi chu diem danh")
    public ResponseEntity<DatTourResponse> capNhatGhiChuDiemDanh(
            @PathVariable String id,
            @Valid @RequestBody GhiChuDiemDanhRequest request,
            Authentication authentication) {
        return ResponseEntity.ok(
                tourService.capNhatGhiChuDiemDanh(id, request.getAttendanceNote(), authentication.getName()));
    }

    /**
     * PUT /api/guide/departures/{id}/close-attendance
     * UC17 — HDV đóng danh sách điểm danh & khởi hành: chuyến → DEPARTED, ghi thời gian khởi hành thực tế.
     */
    @PutMapping("/api/guide/departures/{id}/close-attendance")
    @PreAuthorize("hasRole('TOUR_GUIDE')")
    @Operation(summary = "UC17 - HDV dong danh sach diem danh & khoi hanh")
    public ResponseEntity<com.dev.backend.dto.response.LichKhoiHanhResponse> dongDanhSachDiemDanh(
            @PathVariable String id,
            Authentication authentication) {
        return ResponseEntity.ok(tourService.dongDanhSachDiemDanh(id, authentication.getName()));
    }

    /**
     * PUT /api/guide/departures/{id}/complete
     * UC17 — HDV kết thúc tour (chuyến phải đang DEPARTED): chuyến → COMPLETED, ghi thời gian hoàn thành thực tế,
     * gửi lời mời đánh giá cho khách có mặt (UC18-EX2).
     */
    @PutMapping("/api/guide/departures/{id}/complete")
    @PreAuthorize("hasRole('TOUR_GUIDE')")
    @Operation(summary = "UC17 - HDV ket thuc tour, moi khach co mat danh gia")
    public ResponseEntity<com.dev.backend.dto.response.LichKhoiHanhResponse> hoanThanhChuyenDi(
            @PathVariable String id,
            Authentication authentication) {
        return ResponseEntity.ok(tourService.hoanThanhChuyenDi(id, authentication.getName()));
    }

    // Đặt sau /admin/** và các đường dẫn cố định để không bị nuốt

    /**
     * GET /api/dat-tour/{code} — Chi tiết một booking tour theo mã (chủ booking hoặc nhân viên).
     */
    @GetMapping("/api/dat-tour/{code}")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<DatTourResponse> getChiTietBooking(
            @PathVariable String code,
            Authentication authentication) {
        boolean isStaff = authentication.getAuthorities().stream()
                .anyMatch(a -> STAFF_ROLES.contains(a.getAuthority()));
        return ResponseEntity.ok(tourService.getChiTietBooking(code, authentication.getName(), isStaff));
    }

    /**
     * PUT /api/dat-tour/{code}/cancel — Hủy booking tour (chủ booking tự hủy).
     */
    @PutMapping("/api/dat-tour/{code}/cancel")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<DatTourResponse> huyDatTour(
            @PathVariable String code,
            Authentication authentication) {
        return ResponseEntity.ok(tourService.huyDatTour(code, authentication.getName()));
    }
}
