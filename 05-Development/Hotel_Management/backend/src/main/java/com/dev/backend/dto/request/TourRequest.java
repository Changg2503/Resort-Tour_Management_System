package com.dev.backend.dto.request;

import jakarta.validation.constraints.*;
import lombok.*;
import lombok.experimental.FieldDefaults;

import java.math.BigDecimal;

@FieldDefaults(level = AccessLevel.PRIVATE)
@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class TourRequest {

    @NotBlank(message = "Mã tour không được để trống")
    @Size(max = 20, message = "Mã tour tối đa 20 ký tự")
    String code;

    @NotBlank(message = "Tên tour không được để trống")
    @Size(max = 180, message = "Tên tour tối đa 180 ký tự")
    String name;

    String description;

    String itinerary;

    @NotNull(message = "Thời lượng tour không được để trống")
    @Positive(message = "Thời lượng phải lớn hơn 0")
    BigDecimal durationHours;

    @NotNull(message = "Giá mỗi người không được để trống")
    @Positive(message = "Giá phải lớn hơn 0")
    BigDecimal pricePerPerson;

    @Min(value = 1, message = "Số người tối thiểu phải từ 1")
    Integer minParticipants;

    @Size(max = 255, message = "Điểm hẹn tối đa 255 ký tự")
    String meetingPoint;

    BigDecimal latitude;

    BigDecimal longitude;

    @NotBlank(message = "Cảnh báo an toàn không được để trống")
    String safetyWarning;

    @NotBlank(message = "Thông tin bảo hiểm không được để trống")
    String insuranceInfo;

    @NotBlank(message = "Chính sách hoàn tiền không được để trống")
    String refundPolicy;
}
