package com.dev.backend.service;

import com.dev.backend.constant.enums.BookingStatus;
import com.dev.backend.dto.request.DatTourRequest;
import com.dev.backend.dto.request.TourSearchRequest;
import com.dev.backend.dto.response.BaseResponsePaging;
import com.dev.backend.dto.response.DatTourResponse;
import com.dev.backend.dto.response.PhongLuuTruResponse;
import com.dev.backend.dto.response.TourResponse;
import com.dev.backend.dto.response.WeatherResponse;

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

    /**
     * Lấy dự báo thời tiết cho địa điểm tour.
     * Graceful degradation: trả về WeatherResponse với errorMessage nếu API lỗi (BR-TECH-06).
     */
    WeatherResponse getWeatherForTour(String tourId);

    // ── UC16: Đặt Tour ────────────────────────────────────────────────────

    /** Đặt tour — trừ chỗ nguyên tử trong transaction (BR-BIZ-31). */
    DatTourResponse datTour(DatTourRequest request, String username);

    /** Lượt lưu trú CHECKED_IN của khách để Charge to Room (null nếu không có). */
    PhongLuuTruResponse getPhongDangLuuTru(String username);

    /** Danh sách booking tour của khách đang đăng nhập. */
    List<DatTourResponse> getBookingCuaToi(String username);

    /** Chi tiết một booking theo booking code — chỉ chủ booking hoặc nhân viên. */
    DatTourResponse getChiTietBooking(String bookingCode, String username, boolean isStaff);

    /** Hủy booking tour (chỉ khi status = PENDING hoặc CONFIRMED và chưa khởi hành). */
    DatTourResponse huyDatTour(String bookingCode, String username);

    // ── Admin / Staff ──────────────────────────────────────────────────────

    BaseResponsePaging<DatTourResponse> getAllBookings(int page, int size);

    DatTourResponse adminCapNhatTrangThai(String id, BookingStatus status);
}
