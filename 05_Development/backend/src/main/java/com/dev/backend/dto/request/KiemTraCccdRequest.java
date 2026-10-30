package com.dev.backend.dto.request;

import com.dev.backend.constant.enums.IdType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;
import lombok.ToString;

/** Lễ tân đối chiếu số giấy tờ người đặt khi check-in (gửi trong body, không đưa lên URL). */
@Data
public class KiemTraCccdRequest {
    @NotBlank(message = "Vui lòng nhập số CCCD/Hộ chiếu")
    @Size(max = 30)
    @ToString.Exclude   // BR-LEGAL-01
    private String idNumber;

    private IdType idType;
}
