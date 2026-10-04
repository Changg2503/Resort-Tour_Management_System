package com.dev.backend.dto.response;

import com.dev.backend.constant.enums.Gender;
import com.dev.backend.constant.enums.IdType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * UC02 — hồ sơ định danh. Số giấy tờ LUÔN ở dạng che (BR-LEGAL-06), không bao giờ trả plaintext.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class HoSoKhachResponse {
    private IdType idType;
    private String idNumberMasked;
    private LocalDate idIssuedDate;
    private String idIssuedPlace;
    private LocalDate dateOfBirth;
    private Gender gender;
    private String nationality;
    private String permanentAddress;
    private Boolean hasIdDocument;
    private String idDocumentMime;
    private LocalDateTime idDocumentUploadedAt;
    private Boolean identityConsentGranted;
    private LocalDateTime identityConsentAt;
}
