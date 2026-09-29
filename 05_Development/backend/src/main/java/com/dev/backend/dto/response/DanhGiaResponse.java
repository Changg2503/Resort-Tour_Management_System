package com.dev.backend.dto.response;

import lombok.Builder;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

/** Một bản ghi đánh giá tour (UC18, UC19). */
@Data
@Builder
public class DanhGiaResponse {
    private String id;
    private String datTourId;
    private String bookingCode;
    private String tourId;
    private String tourName;
    private String tourCode;
    private LocalDate departureDate;

    /** Tên người đánh giá — public chỉ hiển thị tên, không lộ email. */
    private String reviewerName;
    /** Chỉ trả cho Admin. */
    private String reviewerEmail;

    private Integer rating;
    private String comment;

    /** PENDING_MODERATION | APPROVED | HIDDEN */
    private String status;
    private Boolean isVisible;
    private String moderatedByName;
    private LocalDateTime moderatedAt;
    private LocalDateTime createdAt;
}
