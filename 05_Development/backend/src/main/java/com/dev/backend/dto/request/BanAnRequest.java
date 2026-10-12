package com.dev.backend.dto.request;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.*;
import lombok.experimental.FieldDefaults;

@FieldDefaults(level = AccessLevel.PRIVATE)
@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class BanAnRequest {

    @NotBlank(message = "Số bàn không được để trống")
    @Size(max = 10, message = "Số bàn không được vượt quá 10 ký tự")
    String tableNumber;

    @NotNull(message = "Sức chứa không được để trống")
    @Min(value = 1, message = "Sức chứa phải lớn hơn 0")
    Integer capacity;

    @Size(max = 50, message = "Khu vực không được vượt quá 50 ký tự")
    String zone;

    Boolean isActive;
}
