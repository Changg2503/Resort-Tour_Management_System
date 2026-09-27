package com.dev.backend.controller;

import com.dev.backend.dto.response.BaseResponse;
import com.dev.backend.dto.response.WeatherResponse;
import com.dev.backend.service.WeatherService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/weather")
@RequiredArgsConstructor
@Tag(name = "Thời tiết", description = "Truy vấn thời tiết Đà Nẵng với cơ chế Adaptive TTL Caching")
public class WeatherController {

    private final WeatherService weatherService;

    @GetMapping("/current")
    @Operation(summary = "Lấy thông tin thời tiết hiện tại ở Đà Nẵng", 
               description = "Thời tiết được tự động lưu bộ nhớ đệm (Adaptive Cache TTL: 20m, 30m, 60m, 120m tùy khung giờ) để tối ưu hóa hạn mức OpenWeather API.")
    public ResponseEntity<BaseResponse<WeatherResponse>> getCurrentWeather() {
        WeatherResponse weather = weatherService.getCurrentWeather();
        return ResponseEntity.ok(BaseResponse.success(weather));
    }
}
