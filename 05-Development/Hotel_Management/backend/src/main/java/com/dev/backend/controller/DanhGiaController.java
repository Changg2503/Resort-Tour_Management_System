package com.dev.backend.controller;

import com.dev.backend.dto.request.DanhGiaRequest;
import com.dev.backend.dto.request.ModerateReviewRequest;
import com.dev.backend.dto.response.BaseResponse;
import com.dev.backend.entity.DanhGia;
import com.dev.backend.service.entities.DanhGiaService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@Tag(name = "Danh Gia", description = "API quản lý Đánh giá Review")
@RestController
@RequestMapping("/api/reviews")
@RequiredArgsConstructor
public class DanhGiaController {

    private final DanhGiaService danhGiaService;

    @Operation(summary = "Gửi đánh giá cho Tour")
    @PostMapping
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<BaseResponse<DanhGia>> submitReview(
            @Valid @RequestBody DanhGiaRequest request) {
        BaseResponse<DanhGia> response = danhGiaService.submitReview(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @Operation(summary = "Kiểm duyệt đánh giá (ADMIN)")
    @PatchMapping("/admin/{id}/moderate")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<BaseResponse<DanhGia>> moderateReview(
            @PathVariable String id,
            @Valid @RequestBody ModerateReviewRequest request) {
        return ResponseEntity.ok(danhGiaService.moderateReview(id, request));
    }
}
