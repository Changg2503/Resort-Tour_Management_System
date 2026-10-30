package com.dev.backend.dto.response;

import com.dev.backend.constant.enums.Gender;
import com.dev.backend.constant.enums.IdType;
import com.dev.backend.constant.enums.TrangThaiKhaiBao;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.time.LocalDateTime;

/** Một khách lưu trú — số giấy tờ chỉ trả dạng che (BR-LEGAL-06). */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class KhaiBaoLuuTruResponse {
    private String id;
    private String chiTietDatPhongId;
    private String roomNumber;
    private String fullName;
    private LocalDate dateOfBirth;
    private Gender gender;
    private IdType idType;
    private String idNumberMasked;
    private String nationality;
    private String permanentAddress;
    private String stayPurpose;
    private Boolean isPrimaryGuest;
    private LocalDateTime declaredAt;
    private LocalDateTime updatedAt;
    private LocalDateTime exportedAt;
    private String exportedByName;
    /** Hạn thông báo lưu trú tính từ thời điểm khách đến (declaredAt). */
    private LocalDateTime hanKhaiBao;
    private TrangThaiKhaiBao trangThai;
}
