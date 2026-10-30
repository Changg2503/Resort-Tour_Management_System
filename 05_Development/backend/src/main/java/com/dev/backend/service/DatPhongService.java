package com.dev.backend.service;

import com.dev.backend.constant.enums.PaymentMethod;
import com.dev.backend.dto.request.CheckInRequest;
import com.dev.backend.dto.request.DatPhongCreateRequest;
import com.dev.backend.dto.request.KiemTraCccdRequest;
import com.dev.backend.dto.response.KiemTraCccdResponse;
import com.dev.backend.dto.response.BaseResponsePaging;
import com.dev.backend.dto.response.DatPhongResponse;

import java.math.BigDecimal;
import java.util.List;

public interface DatPhongService {
    /** Tạo đơn PENDING (giữ phòng). Đơn online trả kèm QR SePay để thanh toán 100% (PAY-01). */
    DatPhongResponse taoDatPhong(DatPhongCreateRequest request, String username);

    /**
     * @trace UC08, UC09 | Lễ tân tạo đơn đặt phòng trực tiếp tại quầy (Walk-in Desk).
     * Khách làm thủ tục nhận phòng trực tiếp theo Luật Cư trú, không cần tài khoản online / consent.
     */
    DatPhongResponse taoDatPhongTaiQuay(DatPhongCreateRequest request, String staffUsername);

    List<DatPhongResponse> layDanhSachDatPhongCuaToi(String username);

    BaseResponsePaging<DatPhongResponse> layTatCaDatPhongAdmin(int page, int size, String search, String status);

    DatPhongResponse layChiTietDatPhong(String id);

    /** PAY-07: lễ tân xác nhận đã thu đủ tiền tại quầy (tiền mặt / thẻ) → ghi thanh_toan + CONFIRMED. */
    DatPhongResponse xacNhanThanhToanTaiQuay(String datPhongId, PaymentMethod method);

    DatPhongResponse checkInLuuTru(String datPhongId, CheckInRequest request);

    /** Đối chiếu số CCCD/Hộ chiếu nhập lúc check-in với số đã lưu khi đặt phòng (không thay đổi dữ liệu). */
    KiemTraCccdResponse kiemTraCccdCheckIn(String datPhongId, KiemTraCccdRequest request);

    DatPhongResponse doiPhongLuuTru(String datPhongId, String phongMoiId);

    DatPhongResponse checkOutLuuTru(String datPhongId);

    DatPhongResponse danhDauNoShow(String datPhongId);

    DatPhongResponse suaDatPhongPending(String datPhongId, DatPhongCreateRequest request);

    DatPhongResponse capNhatDatPhongAdmin(String datPhongId, DatPhongCreateRequest request);

    // ── Chỉ gọi nội bộ từ luồng thanh toán (PaymentConfirmer / PaymentExpirer), không mở ra controller ──

    /** Đã nhận đủ tiền qua SePay → CONFIRMED, ghi nhận số tiền đã trả trước. */
    void xacNhanDaThanhToan(String datPhongId, BigDecimal soTienDaTra);

    /** PAY-03: hủy đơn PENDING quá hạn thanh toán và nhả phòng. Khách không tự hủy đơn. */
    void huyDoQuaHanThanhToan(String datPhongId);
}
