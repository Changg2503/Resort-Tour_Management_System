package com.dev.backend.service;

import com.dev.backend.dto.request.CapNhatDanhGiaRequest;
import com.dev.backend.dto.request.DanhGiaRequest;
import com.dev.backend.dto.response.BaseResponsePaging;
import com.dev.backend.dto.response.DanhGiaResponse;

/**
 * UC18: Gửi, Chỉnh sửa & Xóa Đánh giá & Rating 5 sao
 * UC19: Kiểm duyệt Đánh giá
 */
public interface DanhGiaService {

    /**
     * UC18 — Khách gửi đánh giá cho booking tour của mình.
     * BR-BIZ-35: chỉ khi DatTour.status = COMPLETED.
     * BR-BIZ-36: mỗi booking chỉ 1 review.
     * BR-BIZ-38: trong vòng 30 ngày sau ngày tour.
     * Review mới ở trạng thái PENDING_MODERATION (BR-BIZ-37).
     */
    DanhGiaResponse guiDanhGia(DanhGiaRequest request, String username);

    /**
     * UC18 — Khách chỉnh sửa đánh giá đã gửi.
     * BR-BIZ-37: Review được chuyển về PENDING_MODERATION để kiểm duyệt lại.
     * BR-BIZ-38: Trong vòng 30 ngày sau ngày tour.
     */
    DanhGiaResponse suaDanhGia(String danhGiaId, CapNhatDanhGiaRequest request, String username);

    /**
     * UC18/UC19 — Khách xóa đánh giá của chính mình (hoặc Admin/Manager xóa).
     */
    void xoaDanhGia(String danhGiaId, String username);

    /** Public — review đã duyệt của một tour. */
    BaseResponsePaging<DanhGiaResponse> getDanhGiaTour(String tourId, int page, int size);

    /** UC19 — Admin: danh sách review tour theo trạng thái (null = tất cả, ưu tiên chờ duyệt). */
    BaseResponsePaging<DanhGiaResponse> getDanhSachAdmin(String status, int page, int size);

    /** UC19 — Admin duyệt (APPROVED) hoặc ẩn (HIDDEN) review. */
    DanhGiaResponse duyetDanhGia(String danhGiaId, boolean approved, String moderatorUsername);
}
