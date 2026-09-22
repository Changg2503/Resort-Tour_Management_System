package com.dev.backend.service.impl;

import com.dev.backend.dto.response.BaseResponse;
import com.dev.backend.dto.response.MonAnResponse;
import com.dev.backend.dto.response.NhomMonAnResponse;
import com.dev.backend.entity.MonAn;
import com.dev.backend.entity.NhomMonAn;
import com.dev.backend.mapper.MonAnMapper;
import com.dev.backend.mapper.NhomMonAnMapper;
import com.dev.backend.repository.MonAnRepository;
import com.dev.backend.repository.NhomMonAnRepository;
import com.dev.backend.service.MonAnService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class MonAnServiceImpl implements MonAnService {

    private final NhomMonAnRepository nhomMonAnRepository;
    private final MonAnRepository monAnRepository;
    private final NhomMonAnMapper nhomMonAnMapper;
    private final MonAnMapper monAnMapper;

    @Override
    @Transactional(readOnly = true)
    public BaseResponse<List<NhomMonAnResponse>> getActiveCategories() {
        List<NhomMonAn> categories = nhomMonAnRepository.findByIsActiveTrueOrderBySortOrderAscNameAsc();
        return BaseResponse.success(categories.stream().map(nhomMonAnMapper::toResponse).toList());
    }

    @Override
    @Transactional(readOnly = true)
    public BaseResponse<List<MonAnResponse>> getAvailableItems(String nhomMonAnId) {
        List<MonAn> items = (nhomMonAnId == null || nhomMonAnId.isBlank())
                ? monAnRepository.findByIsAvailableTrueAndNhomMonAn_IsActiveTrueOrderByNhomMonAn_SortOrderAscNameAsc()
                : monAnRepository.findByIsAvailableTrueAndNhomMonAn_IdAndNhomMonAn_IsActiveTrueOrderByNameAsc(nhomMonAnId);
        return BaseResponse.success(items.stream().map(monAnMapper::toResponse).toList());
    }

    @Override
    @Transactional(readOnly = true)
    public BaseResponse<MonAnResponse> getAvailableItemDetail(String id) {
        MonAn item = monAnRepository.findByIdAndIsAvailableTrueAndNhomMonAn_IsActiveTrue(id).orElse(null);
        if (item == null) {
            return BaseResponse.error(404, "Khong tim thay mon an dang kha dung");
        }
        return BaseResponse.success(monAnMapper.toResponse(item));
    }
}
