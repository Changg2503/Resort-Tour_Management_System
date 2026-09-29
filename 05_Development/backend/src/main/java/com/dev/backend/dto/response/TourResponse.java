package com.dev.backend.dto.response;

import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * UC15 — Duyệt Tour & Xem Thời tiết/Bản đồ.
 * Phải trả đủ safetyWarning + insuranceInfo + refundPolicy (BR-LEGAL-16, BR-LEGAL-18).
 */
@Data
@Builder
public class TourResponse {
    private String id;
    private String code;
    private String name;
    private String description;
    private String itinerary;
    private BigDecimal durationHours;
    private BigDecimal pricePerPerson;
    private Integer minParticipants;
    private String meetingPoint;
    private BigDecimal latitude;
    private BigDecimal longitude;

    /** BR-LEGAL-16: Bắt buộc hiển thị cảnh báo an toàn */
    private String safetyWarning;

    /** BR-LEGAL-16: Thông tin bảo hiểm */
    private String insuranceInfo;

    /** BR-LEGAL-18: Chính sách hoàn tiền bắt buộc */
    private String refundPolicy;

    private Boolean isActive;
    private List<String> images;

    /** Danh sách lịch khởi hành còn chỗ (BR-LEGAL-17: kèm thông tin HDV) */
    private List<LichKhoiHanhResponse> departures;

    /** UC18: điểm trung bình các đánh giá đã duyệt (null nếu chưa có). */
    private Double averageRating;

    /** UC18: số đánh giá đã duyệt. */
    private Long reviewCount;

    /** Chỉ trả cho Admin: số booking PENDING/CONFIRMED của tour. */
    private Long activeBookings;

    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
