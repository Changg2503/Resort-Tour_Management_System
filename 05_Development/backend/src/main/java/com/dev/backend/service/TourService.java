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

    /** UC17 — các chuyến được phân công cho HDV từ hôm nay đến {@code soNgay} ngày tới (mục "Sắp tới"). */
    List<com.dev.backend.dto.response.LichKhoiHanhResponse> getMyUpcomingTours(String guideEmail, int soNgay);

    /**
     * Lấy manifest (danh sách khách) của 1 lịch khởi hành (chỉ Tour Guide được phân công mới xem được).
     */
    List<DatTourResponse> getTourManifest(String departureId, String guideEmail);

    /**
     * UC17 — HDV điểm danh một đơn đặt tour bằng nút Có mặt / Vắng mặt:
     *   Có mặt   → COMPLETED
     *   Vắng mặt → NO_SHOW
     * Được đổi qua lại cho tới khi đóng danh sách điểm danh (chuyến còn SCHEDULED / FULL).
     * Chỉ HDV được phân công cho chuyến mới được thao tác (BR-BIZ-34).
     */
    DatTourResponse huongDanVienCapNhatTrangThai(String bookingId, BookingStatus status, String hdvEmail);

    /**
     * UC17 — HDV điểm danh từng người tham gia (Có mặt / Vắng mặt).
     * Trạng thái đơn tự suy ra: còn người chưa điểm danh → CONFIRMED; đủ cả đoàn → COMPLETED nếu có
     * ít nhất 1 người Có mặt, ngược lại NO_SHOW.
     */
    DatTourResponse diemDanhKhachThamGia(String bookingId, String participantId,
                                         com.dev.backend.constant.enums.ParticipantAttendance status, String hdvEmail);

    /**
     * UC17 — HDV ghi chú điểm danh cho một đơn (tối đa 500 ký tự; rỗng = xóa ghi chú).
     * Chỉ được sửa khi danh sách điểm danh chưa đóng.
     */
    DatTourResponse capNhatGhiChuDiemDanh(String bookingId, String attendanceNote, String hdvEmail);

    /**
     * UC17 — HDV đóng danh sách điểm danh & khởi hành:
     * yêu cầu mọi đơn hợp lệ đã được điểm danh; chuyển chuyến sang DEPARTED và ghi actual_departure_at.
     */
    com.dev.backend.dto.response.LichKhoiHanhResponse dongDanhSachDiemDanh(String departureId, String guideEmail);

    /**
     * UC17 — HDV kết thúc tour: chỉ khi chuyến đang DEPARTED; chuyển sang COMPLETED, ghi actual_completion_at
     * và gửi lời mời đánh giá cho các đơn Có mặt (COMPLETED) — UC18-EX2.
     */
    com.dev.backend.dto.response.LichKhoiHanhResponse hoanThanhChuyenDi(String departureId, String guideEmail);

    /** UC17 (BR17-12): id các chuyến đã quá hạn điểm danh (giờ khởi hành + 30 phút) mà danh sách chưa đóng. */
    java.util.List<String> timLichQuaHanDiemDanh();

    /**
     * UC17 (BR17-12, BR17-13): hệ thống tự đóng danh sách điểm danh của 1 chuyến đã quá hạn.
     * Có ít nhất 1 khách Có mặt → đơn chưa điểm danh thành Vắng mặt, chuyến sang DEPARTED.
     * Không có khách Có mặt → giữ nguyên, chờ Quản trị viên hủy chuyến.
     *
     * @return true nếu đã đóng danh sách
     */
    boolean tuDongDongDiemDanh(String departureId);
}
