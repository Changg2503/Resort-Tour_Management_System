package com.dev.backend.service;

import com.dev.backend.constant.enums.PaymentMethod;
import com.dev.backend.dto.response.BaseResponse;
import com.dev.backend.dto.response.HoaDonPhienBanResponse;
import com.dev.backend.entity.DatBan;
import com.dev.backend.entity.ThanhToan;

public interface HoaDonPhienBanService {
    BaseResponse<HoaDonPhienBanResponse> getInvoice(String datBanId);

    /** CASH / CARD ghi nhận đã thanh toán ngay; BANK_TRANSFER tạo (hoặc trả lại) mã VietQR SePay đang chờ. */
    BaseResponse<HoaDonPhienBanResponse> thanhToan(String datBanId, PaymentMethod method, String nguoiDungId);

    /** Khách đang lưu trú: ghi toàn bộ KOT của phiên vào folio phòng thay vì thu trực tiếp. */
    BaseResponse<HoaDonPhienBanResponse> ghiNoPhong(String datBanId, String nguoiDungId);

    /** Khách đang lưu trú: ghi toàn bộ KOT của phiên vào folio phòng (chỉ định mã đặt phòng cụ thể). */
    BaseResponse<HoaDonPhienBanResponse> ghiNoPhong(String datBanId, String datPhongId, String nguoiDungId);

    /** PaymentConfirmer gọi khi SePay xác nhận chuyển khoản FNB_DIRECT — chạy trong cùng transaction. */
    void xacNhanDaThanhToan(ThanhToan thanhToan);

    /** Xác minh hóa đơn phiên bàn đã tất toán trước khi kết thúc phục vụ. */
    boolean isSessionSettled(DatBan datBan);

    /** Cho phép kết thúc khi phiên đã tất toán hoặc thực tế không phát sinh khoản phải thu. */
    boolean canCompleteSession(DatBan datBan);
}
