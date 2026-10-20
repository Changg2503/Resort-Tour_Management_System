package com.dev.backend.dto.request;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.*;
import lombok.experimental.FieldDefaults;

import java.math.BigDecimal;

@FieldDefaults(level = AccessLevel.PRIVATE)
@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class MonAnRequest {

    @NotBlank(message = "Nhóm món không được để trống")
    String nhomMonAnId;

    @NotBlank(message = "Mã món không được để trống")
    @Size(max = 20, message = "Mã món không được vượt quá 20 ký tự")
    String code;

    @NotBlank(message = "Tên món không được để trống")
    @Size(max = 150, message = "Tên món không được vượt quá 150 ký tự")
    String name;

    @Size(max = 500, message = "Mô tả không được vượt quá 500 ký tự")
    String description;

    @NotNull(message = "Giá món không được để trống")
    @DecimalMin(value = "0", inclusive = false, message = "Giá món phải là số nguyên lớn hơn 0.")
    @Digits(integer = 13, fraction = 2, message = "Giá món phải là số nguyên lớn hơn 0.")
    BigDecimal price;

    @Size(max = 500, message = "Đường dẫn ảnh không được vượt quá 500 ký tự")
    String imageUrl;

    @Min(value = 5, message = "Thời gian chuẩn bị phải ít nhất 5 phút")
    Integer prepMinutes;

    Boolean isAvailable;
}
