package com.dev.backend.service;

import com.dev.backend.dto.response.BaseResponse;
import com.dev.backend.dto.response.HoaDonPhienBanResponse;

public interface HoaDonPhienBanService {
    BaseResponse<HoaDonPhienBanResponse> getInvoice(String datBanId);
}
