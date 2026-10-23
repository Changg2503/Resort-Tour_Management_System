package com.dev.backend.dto.request;

import com.fasterxml.jackson.annotation.JsonFormat;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.*;
import lombok.experimental.FieldDefaults;

import java.time.LocalDate;
import java.time.LocalTime;

@FieldDefaults(level = AccessLevel.PRIVATE)
@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class DatBanRequest {
    @Size(max = 50, message = "Khu vực mong muốn không được vượt quá 50 ký tự")
    String preferredZone;

    @NotNull(message = "Ngày đặt bàn không được để trống")
    LocalDate reservationDate;

    @NotNull(message = "Thời gian bắt đầu không được để trống")
    @JsonFormat(pattern = "HH:mm[:ss]")
    LocalTime slotStart;

    @NotNull(message = "Số lượng khách không được để trống")
    @Min(value = 1, message = "Số lượng khách phải lớn hơn 0")
    Integer partySize;

    @NotBlank(message = "Tên liên hệ không được để trống")
    @Size(max = 150, message = "Tên liên hệ không được vượt quá 150 ký tự")
    String contactName;

    @NotBlank(message = "Số điện thoại không được để trống")
    @Size(max = 20, message = "Số điện thoại không được vượt quá 20 ký tự")
    @Pattern(regexp = "^[0-9+()\\s.-]{8,20}$", message = "Số điện thoại không hợp lệ")
    String contactPhone;

    @Email(message = "Email liên hệ không hợp lệ")
    @Size(max = 190, message = "Email liên hệ không được vượt quá 190 ký tự")
    String contactEmail;

    @Size(max = 300, message = "Ghi chú không được vượt quá 300 ký tự")
    String note;
}
