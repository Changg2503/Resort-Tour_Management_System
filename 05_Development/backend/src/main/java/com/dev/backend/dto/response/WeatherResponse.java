package com.dev.backend.dto.response;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.Builder;
import lombok.Data;

import java.util.List;

/**
 * UC15 — Wrapper response từ OpenWeather API (7-day forecast).
 * Nếu API timeout/lỗi → trả null (Graceful Degradation — BR-TECH-06).
 */
@Data
@Builder
@JsonInclude(JsonInclude.Include.NON_NULL)
public class WeatherResponse {
    private String location;
    private Double latitude;
    private Double longitude;
    private List<DailyForecast> forecast;
    private String errorMessage; // Khi API lỗi

    @Data
    @Builder
    public static class DailyForecast {
        private String date;          // "2026-09-25"
        private String description;   // "Partly cloudy"
        private String icon;          // OpenWeather icon code
        private Double tempMin;
        private Double tempMax;
        private Double humidity;
        private Double windSpeed;
        private String warning;       // Cảnh báo nếu thời tiết xấu (BR-LEGAL-16 hỗ trợ)
    }
}
