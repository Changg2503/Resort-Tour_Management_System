package com.dev.backend.controller;

import com.dev.backend.dto.request.BaseFilterRequest;
import com.dev.backend.dto.request.TourRequest;
import com.dev.backend.dto.response.BaseResponse;
import com.dev.backend.dto.response.BaseResponsePaging;
import com.dev.backend.dto.response.TourResponse;
import com.dev.backend.service.entities.TourService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@Tag(name = "Tour", description = "API quản lý Tour du lịch")
@RestController
@RequestMapping("/api/tours")
@RequiredArgsConstructor
public class TourController {

    private final TourService tourService;

    // ─── PUBLIC: Danh sách tour (phân trang, filter, sort) ───
    @Operation(summary = "Danh sách tour (phân trang, filter)")
    @PostMapping("/filter")
    public ResponseEntity<BaseResponse<BaseResponsePaging<TourResponse>>> filter(
            @RequestBody BaseFilterRequest request) {
        return ResponseEntity.ok(tourService.getTourList(request));
    }

    // ─── PUBLIC: Chi tiết 1 tour ───
    @Operation(summary = "Xem chi tiết tour theo ID")
    @GetMapping("/{id}")
    public ResponseEntity<BaseResponse<TourResponse>> detail(@PathVariable String id) {
        return ResponseEntity.ok(tourService.getTourDetail(id));
    }

    // ─── ADMIN: Tạo tour mới ───
    @Operation(summary = "Tạo tour mới (ADMIN)")
    @PostMapping
    public ResponseEntity<BaseResponse<TourResponse>> create(
            @Valid @RequestBody TourRequest request) {
        BaseResponse<TourResponse> response = tourService.createTour(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    // ─── ADMIN: Cập nhật tour (partial update) ───
    @Operation(summary = "Cập nhật tour (ADMIN)")
    @PatchMapping("/{id}")
    public ResponseEntity<BaseResponse<TourResponse>> update(
            @PathVariable String id,
            @RequestBody Map<String, Object> updates) {
        return ResponseEntity.ok(tourService.updateTour(id, updates));
    }

    // ─── ADMIN: Xoá tour ───
    @Operation(summary = "Xoá tour (ADMIN)")
    @DeleteMapping("/{id}")
    public ResponseEntity<BaseResponse<Void>> delete(@PathVariable String id) {
        return ResponseEntity.ok(tourService.deleteTour(id));
    }
}
