package com.dev.backend.dto.response;

import lombok.Builder;
import lombok.Data;

/** Tài khoản TOUR_GUIDE để phân công lịch khởi hành. */
@Data
@Builder
public class HuongDanVienResponse {
    private String id;
    private String fullName;
    private String email;
    private String phone;
}
