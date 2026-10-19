package com.dev.backend.controller;

import com.dev.backend.dto.response.BaseResponse;
import com.dev.backend.dto.response.TongQuanResponse;
import com.dev.backend.service.TongQuanService;
import io.swagger.v3.oas.annotations.Operation;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/tong-quan")
@RequiredArgsConstructor
public class TongQuanController {

    private final TongQuanService tongQuanService;

    @GetMapping
    @PreAuthorize("hasAnyRole('RECEPTIONIST','MANAGER','ADMIN','FNB_STAFF','TOUR_GUIDE')")
    @Operation(summary = "Số liệu trang Tổng quan — mỗi vai trò chỉ nhận các khối được phép xem")
    public ResponseEntity<BaseResponse<TongQuanResponse>> layTongQuan() {
        return ResponseEntity.ok(BaseResponse.success(tongQuanService.layTongQuan()));
    }
}
