package com.dev.backend.service;

import com.dev.backend.dto.request.MonAnRequest;
import com.dev.backend.dto.request.NhomMonAnRequest;
import com.dev.backend.dto.response.BaseResponse;
import com.dev.backend.dto.response.MonAnResponse;
import com.dev.backend.dto.response.NhomMonAnResponse;

import java.util.List;
import org.springframework.data.domain.Page;

public interface MonAnService {
    BaseResponse<List<NhomMonAnResponse>> getActiveCategories();

    BaseResponse<List<NhomMonAnResponse>> getAdminCategories();

    BaseResponse<NhomMonAnResponse> createCategory(NhomMonAnRequest request);

    BaseResponse<NhomMonAnResponse> updateCategory(String id, NhomMonAnRequest request);

    BaseResponse<Void> deleteCategory(String id);

    BaseResponse<Page<MonAnResponse>> getAvailableItems(String nhomMonAnId, int page);

    BaseResponse<MonAnResponse> getAvailableItemDetail(String id);

    BaseResponse<Page<MonAnResponse>> getAdminItems(String keyword, String groupId, int page, int size);

    BaseResponse<MonAnResponse> createItem(MonAnRequest request);

    BaseResponse<MonAnResponse> updateItem(String id, MonAnRequest request);

    BaseResponse<Void> deleteItem(String id);
}
