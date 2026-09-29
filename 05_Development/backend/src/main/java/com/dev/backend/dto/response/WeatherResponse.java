package com.dev.backend.dto.response;

import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.FieldDefaults;

import java.time.Instant;

/** Current weather displayed by the resort-wide weather widget. */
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
