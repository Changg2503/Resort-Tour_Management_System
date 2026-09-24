package com.dev.backend.dto.response;

import lombok.*;
import lombok.experimental.FieldDefaults;

import java.time.Instant;

@FieldDefaults(level = AccessLevel.PRIVATE)
@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class WeatherResponse {
    String cityName;
    Double temp;
    Double feelsLike;
    Double tempMin;
    Double tempMax;
    Integer humidity;
    Double windSpeed;
    String description;
    String icon;
    String seaCondition;
    Integer ttlMinutes;
    Instant updatedAt;
    Boolean isCached;
}
