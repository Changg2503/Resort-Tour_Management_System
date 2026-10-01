package com.dev.backend.dto.request;

import com.dev.backend.constant.enums.Gender;
import com.dev.backend.constant.enums.IdType;
import jakarta.validation.constraints.Past;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.ToString;
import lombok.NoArgsConstructor;

import java.time.LocalDate;

/**
 * UC02 — PUT /api/me/ho-so.
 * idNumber để trống = giữ nguyên số đã lưu (client chỉ nhận bản che, không gửi lại plaintext).
 * Các trường còn lại được ghi đè theo giá trị gửi lên.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class HoSoKhachUpdateRequest {

    private IdType idType;

    /** Dữ liệu nhạy cảm (BR-LEGAL-01) — cần consent IDENTITY_DOCUMENT (BR-LEGAL-02). */
    @Size(max = 30, message = "Số giấy tờ tối đa 30 ký tự")
    @ToString.Exclude   // review s3: không lộ số giấy tờ khi log request (BR-LEGAL-01)
    private String idNumber;

    @PastOrPresent(message = "Ngày cấp không được ở tương lai")
    private LocalDate idIssuedDate;

    @Size(max = 150, message = "Nơi cấp tối đa 150 ký tự")
    private String idIssuedPlace;

    @Past(message = "Ngày sinh phải trước ngày hôm nay")
    private LocalDate dateOfBirth;

    private Gender gender;

    @Size(max = 80, message = "Quốc tịch tối đa 80 ký tự")
    private String nationality;

    @Size(max = 255, message = "Địa chỉ thường trú tối đa 255 ký tự")
    private String permanentAddress;

    /** Checkbox đồng ý xử lý dữ liệu định danh (NĐ 356/2025, Điều 6). */
    private Boolean consentAccepted;
}
