package com.dev.backend.service;

import com.dev.backend.constant.enums.BookingStatus;
import com.dev.backend.dto.request.DatTourRequest;
import com.dev.backend.dto.request.TourSearchRequest;
import com.dev.backend.dto.response.BaseResponsePaging;
import com.dev.backend.dto.response.DatTourResponse;
import com.dev.backend.dto.response.PhongLuuTruResponse;
import com.dev.backend.dto.response.TourResponse;

import java.util.List;

/**
 * UC15: Duyệt Tour & Xem Thời tiết/Bản đồ
 * UC16: Đặt Tour du lịch
 */
public interface TourService {

    // ── UC15: Browse Tour ──────────────────────────────────────────────────

    /** Danh sách tour active, hỗ trợ tìm kiếm & lọc giá. */
    BaseResponsePaging<TourResponse> getDanhSachTour(TourSearchRequest request);

    /** Chi tiết một tour đang mở bán kèm lịch khởi hành còn slot. */
    TourResponse getChiTietTour(String id);

    // ── UC16: Đặt Tour ────────────────────────────────────────────────────

    /** Đặt tour — trừ chỗ nguyên tử trong transaction (BR-BIZ-31). */
    DatTourResponse datTour(DatTourRequest request, String username);

    /** Lượt lưu trú CHECKED_IN của khách để Charge to Room (null nếu không có). */
    PhongLuuTruResponse getPhongDangLuuTru(String username);

    /** Danh sách booking tour của khách đang đăng nhập. */
    List<DatTourResponse> getBookingCuaToi(String username);

    /** Chi tiết một booking theo booking code — chỉ chủ booking hoặc nhân viên. */
    DatTourResponse getChiTietBooking(String bookingCode, String username, boolean isStaff);

    // ── Chỉ gọi nội bộ từ luồng thanh toán (PaymentConfirmer / PaymentExpirer) ──

    /** Đã nhận đủ tiền qua SePay → CONFIRMED, phát vé QR (giữ nguyên luồng ghi nhat_ky_thong_bao có sẵn của tour). */
    void xacNhanDaThanhToan(String datTourId);

    /** PAY-03: hủy booking PENDING quá hạn thanh toán và hoàn chỗ. Khách không tự hủy booking. */
    void huyDoQuaHanThanhToan(String datTourId);

    // ── Admin / Manager ────────────────────────────────────────────────────

    BaseResponsePaging<DatTourResponse> getAllBookings(int page, int size);

    /**
     * Admin/Manager xác nhận (CONFIRMED) hoặc hủy (CANCELLED) booking.
     * - CONFIRMED chỉ với booking đã thanh toán đủ hoặc Charge to Room (PAY-02).
     * - CANCELLED chỉ với booking chưa thanh toán (PENDING) — booking đã trả tiền không hủy.
     * KHÔNG được phép đặt COMPLETED / NO_SHOW — đó là quyền của Hướng dẫn viên.
     */
    DatTourResponse adminCapNhatTrangThai(String id, BookingStatus status);

    // ── Hướng dẫn viên (TOUR_GUIDE) ───────────────────────────────────────

    /**
     * Lấy danh sách lịch khởi hành được phân công cho hướng dẫn viên trong ngày.
     */
    List<com.dev.backend.dto.response.LichKhoiHanhResponse> getMyAssignedTours(String guideEmail, java.time.LocalDate date);

    /**
     * Lấy manifest (danh sách khách) của 1 lịch khởi hành (chỉ Tour Guide được phân công mới xem được).
     */
    List<DatTourResponse> getTourManifest(String departureId, String guideEmail);

    /**
     * Hướng dẫn viên cập nhật kết quả sau chuyến đi:
     *   CONFIRMED → COMPLETED (tour kết thúc tốt)
     *   CONFIRMED → NO_SHOW   (khách vắng mặt)
     * Chỉ cho phép với các booking thuộc lịch mà HDV được phân công.
     */
    DatTourResponse huongDanVienCapNhatTrangThai(String bookingId, BookingStatus status, String hdvEmail);

    /**
     * Hướng dẫn viên kết thúc toàn bộ chuyến đi.
     * Cập nhật trạng thái chuyến đi thành COMPLETED,
     * gửi email mời đánh giá cho tất cả khách hàng đã hoàn thành tour.
     */
    com.dev.backend.dto.response.LichKhoiHanhResponse hoanThanhChuyenDi(String departureId, String guideEmail);
}
