package com.dev.backend.controller;

import com.dev.backend.constant.enums.TrangThaiKhaiBao;
import com.dev.backend.dto.request.DanhDauKhaiBaoRequest;
import com.dev.backend.dto.request.KhaiBaoLuuTruRequest;
import com.dev.backend.dto.response.BaseResponse;
import com.dev.backend.dto.response.KhaiBaoLuuTruNhomResponse;
import com.dev.backend.dto.response.KhaiBaoLuuTruResponse;
import com.dev.backend.dto.response.KhaiBaoLuuTruTongHopResponse;
import com.dev.backend.service.KhaiBaoLuuTruService;
import io.swagger.v3.oas.annotations.Operation;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;

/** Khai báo lưu trú — Luật Cư trú Điều 30 (BR-LEGAL-11..14, UC24 xuất danh sách). */
@RestController
@RequestMapping("/api/khai-bao-luu-tru")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('RECEPTIONIST','MANAGER','ADMIN')")
public class KhaiBaoLuuTruController {

    private static final MediaType XLSX =
            MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");

    private final KhaiBaoLuuTruService khaiBaoLuuTruService;

    @GetMapping
    @Operation(summary = "Danh sách khai báo gom theo đơn; bỏ trống ngay = mọi khách chưa gửi công an")
    public ResponseEntity<BaseResponse<List<KhaiBaoLuuTruNhomResponse>>> layDanhSach(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate ngay,
            @RequestParam(required = false) TrangThaiKhaiBao trangThai,
            @RequestParam(required = false) String keyword) {
        return ResponseEntity.ok(BaseResponse.success(khaiBaoLuuTruService.layDanhSach(ngay, trangThai, keyword)));
    }

    @GetMapping("/tong-hop")
    @Operation(summary = "Số khách đã / chưa / quá hạn khai báo trong ngày và tồn đọng")
    public ResponseEntity<BaseResponse<KhaiBaoLuuTruTongHopResponse>> layTongHop(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate ngay) {
        return ResponseEntity.ok(BaseResponse.success(khaiBaoLuuTruService.layTongHop(ngay)));
    }

    @GetMapping("/dat-phong/{datPhongId}")
    @Operation(summary = "Khai báo lưu trú của một đơn (kèm các phòng đã gán)")
    public ResponseEntity<BaseResponse<KhaiBaoLuuTruNhomResponse>> layTheoDatPhong(@PathVariable String datPhongId) {
        return ResponseEntity.ok(BaseResponse.success(khaiBaoLuuTruService.layTheoDatPhong(datPhongId)));
    }

    @PostMapping
    @Operation(summary = "Thêm khách đến sau cho đơn đang ở")
    public ResponseEntity<BaseResponse<KhaiBaoLuuTruResponse>> themKhach(
            @Valid @RequestBody KhaiBaoLuuTruRequest request) {
        return ResponseEntity.ok(BaseResponse.success(khaiBaoLuuTruService.themKhach(request)));
    }

    @PutMapping("/{id}")
    @Operation(summary = "Sửa khai báo; bản đã gửi công an sẽ chuyển về chưa khai báo")
    public ResponseEntity<BaseResponse<KhaiBaoLuuTruResponse>> capNhat(
            @PathVariable String id, @Valid @RequestBody KhaiBaoLuuTruRequest request) {
        return ResponseEntity.ok(BaseResponse.success(khaiBaoLuuTruService.capNhat(id, request)));
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Xóa khách khai báo nhầm (chưa gửi công an, không phải khách đại diện)")
    public ResponseEntity<BaseResponse<Void>> xoa(@PathVariable String id) {
        khaiBaoLuuTruService.xoa(id);
        return ResponseEntity.ok(BaseResponse.success(null));
    }

    @PostMapping("/danh-dau-da-khai-bao")
    @Operation(summary = "Xác nhận đã gửi thông báo lưu trú cho công an cấp xã")
    public ResponseEntity<BaseResponse<Integer>> danhDauDaKhaiBao(@Valid @RequestBody DanhDauKhaiBaoRequest request) {
        return ResponseEntity.ok(BaseResponse.success(khaiBaoLuuTruService.danhDauDaKhaiBao(request.getIds())));
    }

    @GetMapping("/xuat-file")
    @Operation(summary = "Xuất danh sách khách lưu trú (.xlsx) theo bộ lọc")
    public ResponseEntity<byte[]> xuatFile(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate ngay,
            @RequestParam(required = false) TrangThaiKhaiBao trangThai) {
        byte[] file = khaiBaoLuuTruService.xuatFileExcel(ngay, trangThai);
        String ten = "khai-bao-luu-tru-" + (ngay != null ? ngay : "ton-dong") + ".xlsx";
        return ResponseEntity.ok()
                .contentType(XLSX)
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename(ten, StandardCharsets.UTF_8).build().toString())
                .header(HttpHeaders.CACHE_CONTROL, "no-store")
                .body(file);
    }
}
