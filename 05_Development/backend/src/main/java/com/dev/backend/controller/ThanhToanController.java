package com.dev.backend.controller;

import com.dev.backend.dto.request.TaoThanhToanRequest;
import com.dev.backend.dto.request.TraCuuDonRequest;
import com.dev.backend.dto.response.ThanhToanResponse;
import com.dev.backend.dto.response.TraCuuDonResponse;
import com.dev.backend.service.ThanhToanService;
import io.swagger.v3.oas.annotations.Operation;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

/**
 * Thanh toán SePay (PAY-01..10). Khách không có tài khoản nhận QR ngay trong response tạo đơn,
 * sau đó dùng paymentCode để xem trạng thái / bấm "Tôi đã chuyển khoản" (public, đã rate limit).
 */
@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class ThanhToanController {

    private final ThanhToanService thanhToanService;

    @PostMapping("/thanh-toan/sepay")
    @PreAuthorize("isAuthenticated()")   // chủ đơn hoặc nhân viên — kiểm tra ở service
    @Operation(summary = "Lấy lại QR SePay cho đơn đang chờ thanh toán (khách có tài khoản)")
    public ResponseEntity<ThanhToanResponse> layHoacTaoThanhToan(@Valid @RequestBody TaoThanhToanRequest request) {
        return ResponseEntity.ok(thanhToanService.layHoacTaoThanhToan(request));
    }

    @GetMapping("/thanh-toan/{paymentCode}")
    @Operation(summary = "Trạng thái thanh toán (public, không chứa thông tin cá nhân)")
    public ResponseEntity<ThanhToanResponse> layTrangThai(@PathVariable String paymentCode) {
        return ResponseEntity.ok(thanhToanService.layTrangThai(paymentCode));
    }

    @PostMapping("/thanh-toan/{paymentCode}/kiem-tra")
    @Operation(summary = "Nút 'Tôi đã chuyển khoản' — kiểm tra giao dịch qua SePay API")
    public ResponseEntity<ThanhToanResponse> kiemTra(@PathVariable String paymentCode) {
        return ResponseEntity.ok(thanhToanService.kiemTraQuaSepay(paymentCode));
    }

    @PostMapping("/thanh-toan/{paymentCode}/huy")
    @Operation(summary = "Khách bỏ đơn CHƯA thanh toán — nhả phòng / chỗ tour ngay (đơn đã thanh toán không hủy được)")
    public ResponseEntity<ThanhToanResponse> huyDonChuaThanhToan(@PathVariable String paymentCode) {
        return ResponseEntity.ok(thanhToanService.huyDonChuaThanhToan(paymentCode));
    }

    @PostMapping("/tra-cuu-don")
    @Operation(summary = "Tra cứu đơn bằng mã đơn + email (khách không có tài khoản)")
    public ResponseEntity<TraCuuDonResponse> traCuuDon(@Valid @RequestBody TraCuuDonRequest request) {
        return ResponseEntity.ok(thanhToanService.traCuuDon(request));
    }
}
