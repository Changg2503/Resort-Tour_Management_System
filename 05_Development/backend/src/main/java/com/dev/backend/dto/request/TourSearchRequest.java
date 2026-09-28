package com.dev.backend.dto.request;

import lombok.Data;

import java.math.BigDecimal;

/**
 * UC15 — Tham số tìm kiếm / lọc danh sách tour.
 */
@Data
public class TourSearchRequest {
    private String keyword;
    private BigDecimal minPrice;
    private BigDecimal maxPrice;
    private int page = 0;
    private int size = 10;
}
