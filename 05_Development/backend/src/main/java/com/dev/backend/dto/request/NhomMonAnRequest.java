package com.dev.backend.dto.request;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.*;
import lombok.experimental.FieldDefaults;

@FieldDefaults(level = AccessLevel.PRIVATE)
@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class NhomMonAnRequest {

    @NotBlank(message = "Tên nhóm món không được để trống")
    @Size(max = 100, message = "Tên nhóm món không được vượt quá 100 ký tự")
    String name;

    @Min(value = 0, message = "Thứ tự hiển thị không được âm")
    Integer sortOrder;

    Boolean isActive;
}
