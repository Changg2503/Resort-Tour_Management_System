package com.dev.backend.service;

import com.dev.backend.dto.response.BaseResponse;
import com.dev.backend.dto.response.MonAnResponse;
import com.dev.backend.dto.response.NhomMonAnResponse;

import java.util.List;
import org.springframework.data.domain.Page;

public interface MonAnService {

    BaseResponse<List<NhomMonAnResponse>> getActiveCategories();

    BaseResponse<Page<MonAnResponse>> getAvailableItems(String nhomMonAnId, int page);

    BaseResponse<MonAnResponse> getAvailableItemDetail(String id);
}
