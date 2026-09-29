package com.dev.backend.service;

import com.dev.backend.constant.enums.BookingStatus;
import com.dev.backend.dto.request.LichKhoiHanhRequest;
import com.dev.backend.dto.request.TourRequest;
import com.dev.backend.dto.response.BaseResponsePaging;
import com.dev.backend.dto.response.DatTourResponse;
import com.dev.backend.dto.response.HuongDanVienResponse;
import com.dev.backend.dto.response.LichKhoiHanhResponse;
import com.dev.backend.dto.response.TourResponse;

import java.time.LocalDate;
import java.util.List;

/**
 * UC04 — Tour Catalog Management (Admin / Manager):
 * CRUD tour, lịch khởi hành, phân công HDV và danh sách khách đã đặt tour.
 */
public interface AdminTourService {

    // ── Tour ───────────────────────────────────────────────────────────────

    BaseResponsePaging<TourResponse> getDanhSachTour(String keyword, Boolean active, int page, int size);

    /** Chi tiết tour kèm toàn bộ lịch khởi hành (mọi trạng thái). */
    TourResponse getChiTietTour(String id);

    TourResponse taoTour(TourRequest request);

    TourResponse capNhatTour(String id, TourRequest request);

    /** Bật / tắt mở bán (thay cho xóa khi tour đã có lịch sử booking). */
    TourResponse capNhatTrangThaiBan(String id, boolean active);

    /** Xóa tour — chỉ khi chưa từng có booking (BR-BIZ-09). */
    void xoaTour(String id);

    // ── Lịch khởi hành ─────────────────────────────────────────────────────

    LichKhoiHanhResponse taoLichKhoiHanh(String tourId, LichKhoiHanhRequest request);

    LichKhoiHanhResponse capNhatLichKhoiHanh(String lichId, LichKhoiHanhRequest request);

    /** Xóa lịch — chỉ khi chưa có booking nào. */
    void xoaLichKhoiHanh(String lichId);

    List<HuongDanVienResponse> getDanhSachHuongDanVien();

    // ── Khách đặt tour ─────────────────────────────────────────────────────

    BaseResponsePaging<DatTourResponse> getDanhSachKhachDatTour(
            String tourId, String lichId, BookingStatus status,
            LocalDate fromDate, LocalDate toDate, String keyword, int page, int size);

    DatTourResponse getChiTietBooking(String id);
}
