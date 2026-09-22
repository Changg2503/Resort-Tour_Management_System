package com.dev.backend.controller;

import com.dev.backend.dto.response.BaseResponse;
import com.dev.backend.dto.response.MonAnResponse;
import com.dev.backend.dto.response.NhomMonAnResponse;
import com.dev.backend.service.MonAnService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/mon-an")
@RequiredArgsConstructor
@Tag(name = "Mon an", description = "Doc menu nha hang")
public class MonAnController {

    private final MonAnService monAnService;

    @GetMapping("/nhom")
    @Operation(summary = "Danh sach nhom mon dang hoat dong")
    public ResponseEntity<BaseResponse<List<NhomMonAnResponse>>> getCategories() {
        return ResponseEntity.ok(monAnService.getActiveCategories());
    }

    @GetMapping
    @Operation(summary = "Danh sach mon dang kha dung")
    public ResponseEntity<BaseResponse<List<MonAnResponse>>> getItems(
            @RequestParam(required = false) String nhomMonAnId) {
        return ResponseEntity.ok(monAnService.getAvailableItems(nhomMonAnId));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Chi tiet mon dang kha dung")
    public ResponseEntity<BaseResponse<MonAnResponse>> getDetail(@PathVariable String id) {
        return ResponseEntity.ok(monAnService.getAvailableItemDetail(id));
    }
}
