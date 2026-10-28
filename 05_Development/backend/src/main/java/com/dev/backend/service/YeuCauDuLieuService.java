package com.dev.backend.service;

import com.dev.backend.constant.enums.DataRequestStatus;
import com.dev.backend.dto.request.YeuCauDuLieuCreateRequest;
import com.dev.backend.dto.request.YeuCauDuLieuRejectRequest;
import com.dev.backend.dto.response.BaseResponsePaging;
import com.dev.backend.dto.response.YeuCauDuLieuResponse;

import java.time.LocalDateTime;
import java.util.List;

/**
 * UC05 — Quyền xóa dữ liệu (NĐ 356/2025). Chủ thể "của tôi" lấy từ SecurityContext (chống IDOR).
 * Lỗi nghiệp vụ ném CommonException với HTTP status thật.
 */
public interface YeuCauDuLieuService {

    /** Khách gửi yêu cầu xóa (xác nhận mật khẩu). 400 sai mật khẩu, 409 còn booking / đã có yêu cầu, 403 nhân viên. */
    YeuCauDuLieuResponse guiYeuCauXoa(YeuCauDuLieuCreateRequest request);

    List<YeuCauDuLieuResponse> cuaToi();

    /** status null = tất cả; mới gửi lên đầu, phân trang. */
    BaseResponsePaging<YeuCauDuLieuResponse> layTatCaYeuCauAdmin(DataRequestStatus status, int page, int size);

    /** Duyệt (RECEIVED -> PROCESSING) rồi thực thi ngay ở transaction riêng (-> COMPLETED; lỗi thì giữ PROCESSING). */
    YeuCauDuLieuResponse duyetYeuCau(String id);

    YeuCauDuLieuResponse tuChoiYeuCau(String id, YeuCauDuLieuRejectRequest request);

    /** EF05-B: cảnh báo yêu cầu RECEIVED quá hạn chưa duyệt. Trả số yêu cầu vừa cảnh báo. */
    int escalateUnreviewed(LocalDateTime now);

    /** BR-LEGAL-03: thử thực thi lại các yêu cầu PROCESSING. Trả số yêu cầu thực thi thành công. */
    int retryProcessing(LocalDateTime now);
}
