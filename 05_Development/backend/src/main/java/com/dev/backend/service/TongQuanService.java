package com.dev.backend.service;

import com.dev.backend.dto.response.TongQuanResponse;

public interface TongQuanService {

    /** Số liệu trang Tổng quan theo vai trò của người đang đăng nhập. */
    TongQuanResponse layTongQuan();
}
