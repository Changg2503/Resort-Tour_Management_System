package com.dev.backend.dto.request;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.*;
import lombok.experimental.FieldDefaults;

@FieldDefaults(level = AccessLevel.PRIVATE)
@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class DatTourRequest {

    @NotBlank(message = "Lịch khởi hành không được để trống")
    String lichKhoiHanhId;

    @NotBlank(message = "Tên liên hệ không được để trống")
    String contactName;

    @NotBlank(message = "Số điện thoại liên hệ không được để trống")
    String contactPhone;

    @NotNull(message = "Số người tham gia không được để trống")
    @Min(value = 1, message = "Số người tham gia ít nhất là 1")
    Integer numParticipants;

    @Builder.Default
    Boolean chargeToRoom = false;

    String datPhongId; // Required if chargeToRoom is true
}
