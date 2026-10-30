package com.dev.backend.dto.response;

/**
 * @trace UC06, UC07 | BR-BIZ-11, BR-BIZ-12
 * Projection kết quả đếm số phòng trống khả dụng nhỏ nhất trong dải ngày.
 */
public interface HangPhongAvailabilityProjection {
    String getHangPhongId();
    Long getSoPhongTrong();
}

