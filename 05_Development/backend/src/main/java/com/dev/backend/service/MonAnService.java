package com.dev.backend.service;

import com.dev.backend.dto.response.BaseResponse;
import com.dev.backend.dto.response.MonAnResponse;
import com.dev.backend.dto.response.NhomMonAnResponse;

import java.util.List;

public interface MonAnService {
    BaseResponse<List<NhomMonAnResponse>> getActiveCategories();

    BaseResponse<List<MonAnResponse>> getAvailableItems(String nhomMonAnId);

    BaseResponse<MonAnResponse> getAvailableItemDetail(String id);
}
