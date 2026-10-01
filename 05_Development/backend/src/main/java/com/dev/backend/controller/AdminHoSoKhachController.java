package com.dev.backend.controller;

import com.dev.backend.dto.response.BaseResponse;
import com.dev.backend.dto.response.HoSoKhachResponse;
import com.dev.backend.service.HoSoKhachService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * UC02 — nhân viên xem hồ sơ định danh khách. BR-LEGAL-06: RBAC ở backend, số giấy tờ luôn che.
 * FNB_STAFF, TOUR_GUIDE, GUEST -> 403.
 */
@RestController
@RequestMapping("/api/admin/khach/{nguoiDungId}/ho-so")
@RequiredArgsConstructor
public class AdminHoSoKhachController {

    private final HoSoKhachService hoSoKhachService;

    @GetMapping
    @PreAuthorize("hasAnyRole('RECEPTIONIST','ADMIN')")   // BR-LEGAL-06: chỉ Lễ tân / Admin
    public ResponseEntity<BaseResponse<HoSoKhachResponse>> getHoSo(@PathVariable String nguoiDungId) {
        return ResponseEntity.ok(BaseResponse.success(hoSoKhachService.getForStaff(nguoiDungId)));
    }

    /** Ảnh giấy tờ chỉ cho Lễ tân (đối chiếu khi check-in) và Admin. */
    @GetMapping("/giay-to")
    @PreAuthorize("hasAnyRole('RECEPTIONIST','ADMIN')")
    public ResponseEntity<byte[]> getGiayTo(@PathVariable String nguoiDungId) {
        return HoSoKhachController.fileResponse(hoSoKhachService.downloadForStaff(nguoiDungId));
    }
}
