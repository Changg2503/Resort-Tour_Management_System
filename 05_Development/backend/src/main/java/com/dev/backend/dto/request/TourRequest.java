package com.dev.backend.dto.request;

import jakarta.validation.constraints.*;
import lombok.Data;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/**
 * UC04 — Tạo / cập nhật tour (Tour Catalog Management).
 * BR-LEGAL-16: bắt buộc đủ Cảnh báo an toàn + Bảo hiểm + Chính sách hoàn tiền.
 * BR-BIZ-07 / BR04-3: giá > 0. BR-BIZ-08: tour đang mở bán phải có ít nhất 1 ảnh (kiểm tra ở service).
 */
@Data
public class TourRequest {

    @NotBlank(message = "Mã tour không được để trống")
    @Size(max = 20, message = "Mã tour tối đa 20 ký tự")
    @Pattern(regexp = "^[A-Za-z0-9_-]+$", message = "Mã tour chỉ gồm chữ, số, '-' hoặc '_'")
    private String code;

    @NotBlank(message = "Tên tour không được để trống")
    @Size(max = 180, message = "Tên tour tối đa 180 ký tự")
    private String name;

    private String description;

    private String itinerary;

    @NotNull(message = "Thời lượng là bắt buộc")
    @DecimalMin(value = "0.5", message = "Thời lượng tối thiểu 0,5 giờ")
    @DecimalMax(value = "999.99", message = "Thời lượng quá lớn")
    private BigDecimal durationHours;

    @NotNull(message = "Giá mỗi người là bắt buộc")
    @DecimalMin(value = "0", inclusive = false, message = "Giá tour phải lớn hơn 0")
    @Digits(integer = 13, fraction = 2, message = "Giá không hợp lệ")
    private BigDecimal pricePerPerson;

    @NotNull(message = "Số người tối thiểu là bắt buộc")
    @Min(value = 1, message = "Số người tối thiểu phải ≥ 1")
    @Max(value = 100, message = "Số người tối thiểu tối đa 100")
    private Integer minParticipants;

    @Size(max = 255, message = "Điểm hẹn tối đa 255 ký tự")
    private String meetingPoint;

    @DecimalMin(value = "-90") @DecimalMax(value = "90")
    private BigDecimal latitude;

    @DecimalMin(value = "-180") @DecimalMax(value = "180")
    private BigDecimal longitude;

    @NotBlank(message = "Cảnh báo an toàn là bắt buộc (Luật Du lịch 2017, Chương VI)")
    private String safetyWarning;

    @NotBlank(message = "Thông tin bảo hiểm là bắt buộc (Luật Du lịch 2017, Chương VI)")
    private String insuranceInfo;

    @NotBlank(message = "Chính sách hoàn tiền là bắt buộc")
    private String refundPolicy;

    private Boolean isActive = true;

    /** Danh sách URL ảnh theo thứ tự hiển thị — thay thế toàn bộ ảnh cũ. */
    @Size(max = 10, message = "Tối đa 10 ảnh")
    private List<@NotBlank @Size(max = 500, message = "URL ảnh tối đa 500 ký tự") String> images = new ArrayList<>();
}
