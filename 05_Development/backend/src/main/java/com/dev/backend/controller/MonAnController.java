package com.dev.backend.controller;

import com.dev.backend.dto.request.MonAnRequest;
import com.dev.backend.dto.request.NhomMonAnRequest;
import com.dev.backend.dto.response.BaseResponse;
import com.dev.backend.dto.response.MonAnResponse;
import com.dev.backend.dto.response.NhomMonAnResponse;
import com.dev.backend.service.MonAnService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import org.springframework.data.domain.Page;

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

    @GetMapping("/admin/nhom")
    @PreAuthorize("hasAnyRole('MANAGER','ADMIN')")
    @Operation(summary = "Danh sach nhom mon cho quan tri, bao gom inactive")
    public ResponseEntity<BaseResponse<List<NhomMonAnResponse>>> getAdminCategories() {
        return ResponseEntity.ok(monAnService.getAdminCategories());
    }

    @PostMapping("/admin/nhom")
    @PreAuthorize("hasAnyRole('MANAGER','ADMIN')")
    @Operation(summary = "Tao nhom mon")
    public ResponseEntity<BaseResponse<NhomMonAnResponse>> createCategory(
            @Valid @RequestBody NhomMonAnRequest request) {
        BaseResponse<NhomMonAnResponse> response = monAnService.createCategory(request);
        return ResponseEntity.status(response.getCode()).body(response);
    }

    @PutMapping("/admin/nhom/{id}")
    @PreAuthorize("hasAnyRole('MANAGER','ADMIN')")
    @Operation(summary = "Cap nhat nhom mon")
    public ResponseEntity<BaseResponse<NhomMonAnResponse>> updateCategory(
            @PathVariable String id,
            @Valid @RequestBody NhomMonAnRequest request) {
        BaseResponse<NhomMonAnResponse> response = monAnService.updateCategory(id, request);
        return ResponseEntity.status(response.getCode()).body(response);
    }

    @DeleteMapping("/admin/nhom/{id}")
    @PreAuthorize("hasAnyRole('MANAGER','ADMIN')")
    @Operation(summary = "Xoa nhom mon khi chua co mon an lien quan")
    public ResponseEntity<BaseResponse<Void>> deleteCategory(@PathVariable String id) {
        BaseResponse<Void> response = monAnService.deleteCategory(id);
        return ResponseEntity.status(response.getCode()).body(response);
    }

    @GetMapping
    @Operation(summary = "Danh sach mon dang kha dung")
    public ResponseEntity<BaseResponse<Page<MonAnResponse>>> getItems(
            @RequestParam(required = false) String nhomMonAnId,
            @RequestParam(defaultValue = "0") int page) {
        return ResponseEntity.ok(monAnService.getAvailableItems(nhomMonAnId, Math.max(page, 0)));
    }

    @GetMapping("/admin")
    @PreAuthorize("hasAnyRole('MANAGER','ADMIN')")
    @Operation(summary = "Danh sach mon cho quan tri, bao gom unavailable")
    public ResponseEntity<BaseResponse<Page<MonAnResponse>>> getAdminItems(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String groupId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "9") int size) {
        return ResponseEntity.ok(monAnService.getAdminItems(keyword, groupId, Math.max(page, 0), size));
    }

    @PostMapping("/admin")
    @PreAuthorize("hasAnyRole('MANAGER','ADMIN')")
    @Operation(summary = "Tao mon an")
    public ResponseEntity<BaseResponse<MonAnResponse>> createItem(@Valid @RequestBody MonAnRequest request) {
        BaseResponse<MonAnResponse> response = monAnService.createItem(request);
        return ResponseEntity.status(response.getCode()).body(response);
    }

    @PutMapping("/admin/{id}")
    @PreAuthorize("hasAnyRole('MANAGER','ADMIN')")
    @Operation(summary = "Cap nhat mon an")
    public ResponseEntity<BaseResponse<MonAnResponse>> updateItem(
            @PathVariable String id,
            @Valid @RequestBody MonAnRequest request) {
        BaseResponse<MonAnResponse> response = monAnService.updateItem(id, request);
        return ResponseEntity.status(response.getCode()).body(response);
    }

    @DeleteMapping("/admin/{id}")
    @PreAuthorize("hasAnyRole('MANAGER','ADMIN')")
    @Operation(summary = "Xoa mon an khi chua co lich su don mon")
    public ResponseEntity<BaseResponse<Void>> deleteItem(@PathVariable String id) {
        BaseResponse<Void> response = monAnService.deleteItem(id);
        return ResponseEntity.status(response.getCode()).body(response);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Chi tiet mon dang kha dung")
    public ResponseEntity<BaseResponse<MonAnResponse>> getDetail(@PathVariable String id) {
        return ResponseEntity.ok(monAnService.getAvailableItemDetail(id));
    }
}
