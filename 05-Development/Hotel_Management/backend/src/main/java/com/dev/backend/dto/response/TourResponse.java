package com.dev.backend.dto.response;

import com.dev.backend.constant.enums.DepartureStatus;
import lombok.*;
import lombok.experimental.FieldDefaults;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;

@FieldDefaults(level = AccessLevel.PRIVATE)
@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class TourResponse {

    String id;
    String code;
    String name;
    String description;
    String itinerary;
    BigDecimal durationHours;
    BigDecimal pricePerPerson;
    Integer minParticipants;
    String meetingPoint;
    BigDecimal latitude;
    BigDecimal longitude;
    String safetyWarning;
    String insuranceInfo;
    String refundPolicy;
    Boolean isActive;
    LocalDateTime createdAt;
    LocalDateTime updatedAt;

    List<ImageItem> images;
    List<DepartureItem> departures;

    // ─── Nested DTO cho ảnh tour ───
    @FieldDefaults(level = AccessLevel.PRIVATE)
    @Getter @Setter @AllArgsConstructor @NoArgsConstructor @Builder
    public static class ImageItem {
        String id;
        String imageUrl;
        String caption;
        Integer sortOrder;
    }

    // ─── Nested DTO cho lịch khởi hành ───
    @FieldDefaults(level = AccessLevel.PRIVATE)
    @Getter @Setter @AllArgsConstructor @NoArgsConstructor @Builder
    public static class DepartureItem {
        String id;
        LocalDate departureDate;
        LocalTime departureTime;
        Integer capacity;
        Integer bookedSeats;
        DepartureStatus status;
        String guideId;
        String guideName;
    }
}
