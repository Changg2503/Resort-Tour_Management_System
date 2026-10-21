package com.dev.backend.service;

import com.dev.backend.dto.request.BanAnAvailabilityRequest;
import com.dev.backend.dto.request.BanAnRequest;
import com.dev.backend.dto.response.BanAnResponse;
import com.dev.backend.dto.response.BaseResponse;

import java.util.List;

public interface BanAnService {
    BaseResponse<List<BanAnResponse>> getActiveTables();

    BaseResponse<List<String>> getActiveZones();

    BaseResponse<List<BanAnResponse>> getAdminTables();

    BaseResponse<List<BanAnResponse>> getAvailableTables(BanAnAvailabilityRequest request);

    BaseResponse<BanAnResponse> createTable(BanAnRequest request);

    BaseResponse<BanAnResponse> updateTable(String id, BanAnRequest request);

    BaseResponse<Void> deleteTable(String id);

    boolean isTableAvailable(String banAnId, BanAnAvailabilityRequest request);
}
