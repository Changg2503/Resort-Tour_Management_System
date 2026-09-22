package com.dev.backend.service;

import com.dev.backend.dto.request.BanAnAvailabilityRequest;
import com.dev.backend.dto.response.BanAnResponse;
import com.dev.backend.dto.response.BaseResponse;

import java.util.List;

public interface BanAnService {
    BaseResponse<List<BanAnResponse>> getActiveTables();

    BaseResponse<List<BanAnResponse>> getAvailableTables(BanAnAvailabilityRequest request);

    boolean isTableAvailable(String banAnId, BanAnAvailabilityRequest request);
}
