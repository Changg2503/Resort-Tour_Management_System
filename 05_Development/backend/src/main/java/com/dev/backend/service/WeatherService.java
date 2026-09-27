package com.dev.backend.service;

import com.dev.backend.dto.response.WeatherResponse;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.util.UriComponentsBuilder;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalTime;
import java.time.ZoneId;

@Service
@Slf4j
public class WeatherService {

    @Value("${OPENWEATHER_API_KEY:}")
    private String apiKey;

    @Value("${openweather.url:https://api.openweathermap.org/data/2.5/weather}")
    private String apiUrl;

    @Value("${openweather.lat:16.0544}")
    private double latitude;

    @Value("${openweather.lon:108.2022}")
    private double longitude;

    @Value("${openweather.city-name:Đà Nẵng}")
    private String defaultCityName;

    private final RestTemplate restTemplate = new RestTemplate();
    private final ObjectMapper objectMapper = new ObjectMapper();

    private WeatherResponse cachedResponse;
    private Instant lastFetchedAt;
    private final Object lock = new Object();

    /**
     * Tính toán TTL thích ứng theo hành vi khách du lịch:
     * - 06h -> 14h: 20 phút / lần (Khung giờ vàng ăn sáng, tắm biển, khởi hành tour)
     * - 14h -> 18h: 30 phút / lần (Khung giờ chiều muộn, chuẩn bị ngắm hoàng hôn)
     * - 18h -> 00h: 60 phút / lần (Khung giờ tối, thời tiết biển đã ổn định)
     * - 00h -> 06h: 120 phút / lần (Nửa đêm về sáng, khách nghỉ ngơi)
     */
    public int calculateCurrentTtlMinutes() {
        int hour = LocalTime.now(ZoneId.of("Asia/Ho_Chi_Minh")).getHour();
        if (hour >= 6 && hour < 14) {
            return 20;
        } else if (hour >= 14 && hour < 18) {
            return 30;
        } else if (hour >= 18) {
            return 60;
        } else {
            return 120;
        }
    }

    public WeatherResponse getCurrentWeather() {
        synchronized (lock) {
            int currentTtlMinutes = calculateCurrentTtlMinutes();

            if (cachedResponse != null && lastFetchedAt != null) {
                Duration elapsed = Duration.between(lastFetchedAt, Instant.now());
                if (elapsed.toMinutes() < currentTtlMinutes) {
                    cachedResponse.setIsCached(true);
                    cachedResponse.setTtlMinutes(currentTtlMinutes);
                    return cachedResponse;
                }
            }

            try {
                WeatherResponse fresh = fetchFromOpenWeather(currentTtlMinutes);
                this.cachedResponse = fresh;
                this.lastFetchedAt = Instant.now();
                log.info("Cập nhật thời tiết Đà Nẵng từ OpenWeather thành công. TTL hiện tại: {} phút", currentTtlMinutes);
                return fresh;
            } catch (Exception e) {
                log.error("Không thể kết nối tới OpenWeather API ({}). Đang sử dụng dữ liệu dự phòng.", e.getMessage());
                if (cachedResponse != null) {
                    cachedResponse.setIsCached(true);
                    cachedResponse.setTtlMinutes(currentTtlMinutes);
                    return cachedResponse;
                }
                return getFallbackWeather(currentTtlMinutes);
            }
        }
    }

    private WeatherResponse fetchFromOpenWeather(int ttlMinutes) throws Exception {
        String requestUri = UriComponentsBuilder.fromUriString(apiUrl)
                .queryParam("lat", latitude)
                .queryParam("lon", longitude)
                .queryParam("appid", apiKey)
                .queryParam("units", "metric")
                .queryParam("lang", "vi")
                .toUriString();

        String rawJson = restTemplate.getForObject(requestUri, String.class);
        JsonNode root = objectMapper.readTree(rawJson);

        JsonNode main = root.path("main");
        JsonNode weatherArr = root.path("weather");
        JsonNode wind = root.path("wind");

        double temp = main.path("temp").asDouble(28.0);
        double feelsLike = main.path("feels_like").asDouble(temp);
        double tempMin = main.path("temp_min").asDouble(temp - 1.5);
        double tempMax = main.path("temp_max").asDouble(temp + 1.5);
        int humidity = main.path("humidity").asInt(75);
        double windSpeed = wind.path("speed").asDouble(3.5);

        String description = "Trời quang, nắng nhẹ";
        String icon = "01d";
        if (weatherArr.isArray() && !weatherArr.isEmpty()) {
            JsonNode firstWeather = weatherArr.get(0);
            description = capitalizeFirst(firstWeather.path("description").asText("Trời quang mây"));
            icon = firstWeather.path("icon").asText("01d");
        }

        String seaCondition = assessSeaCondition(windSpeed);

        return WeatherResponse.builder()
                .cityName(defaultCityName)
                .temp(roundOneDecimal(temp))
                .feelsLike(roundOneDecimal(feelsLike))
                .tempMin(roundOneDecimal(tempMin))
                .tempMax(roundOneDecimal(tempMax))
                .humidity(humidity)
                .windSpeed(roundOneDecimal(windSpeed * 3.6)) // m/s sang km/h
                .description(description)
                .icon(icon)
                .seaCondition(seaCondition)
                .ttlMinutes(ttlMinutes)
                .updatedAt(Instant.now())
                .isCached(false)
                .build();
    }

    private String assessSeaCondition(double windSpeedMps) {
        if (windSpeedMps < 5.5) {
            return "Biển êm, sóng nhẹ — Thích hợp bơi lội & du thuyền";
        } else if (windSpeedMps < 10.8) {
            return "Gió vừa, sóng biển nhấp nhô — Thích hợp tắm gần bờ";
        } else {
            return "Biển động, gió mạnh — Hạn chế hoạt động ra khơi";
        }
    }

    private WeatherResponse getFallbackWeather(int ttlMinutes) {
        return WeatherResponse.builder()
                .cityName(defaultCityName)
                .temp(28.5)
                .feelsLike(30.0)
                .tempMin(26.0)
                .tempMax(31.5)
                .humidity(76)
                .windSpeed(12.5)
                .description("Trời quang mây, nắng ấm")
                .icon("02d")
                .seaCondition("Biển êm, sóng nhẹ — Thích hợp bơi lội & du thuyền")
                .ttlMinutes(ttlMinutes)
                .updatedAt(Instant.now())
                .isCached(true)
                .build();
    }

    private double roundOneDecimal(double val) {
        return Math.round(val * 10.0) / 10.0;
    }

    private String capitalizeFirst(String str) {
        if (str == null || str.isEmpty()) return str;
        return Character.toUpperCase(str.charAt(0)) + str.substring(1);
    }
}
