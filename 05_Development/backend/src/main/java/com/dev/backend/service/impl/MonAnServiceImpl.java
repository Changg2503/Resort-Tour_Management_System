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
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

@Service
@RequiredArgsConstructor
public class MonAnServiceImpl implements MonAnService {

    private static final int MENU_PAGE_SIZE = 9;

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
    public BaseResponse<Page<MonAnResponse>> getAvailableItems(String nhomMonAnId, int page) {
        Sort sort = (nhomMonAnId == null || nhomMonAnId.isBlank())
                ? Sort.by("nhomMonAn.sortOrder").ascending().and(Sort.by("name").ascending())
                : Sort.by("name").ascending();
        Pageable pageable = PageRequest.of(page, MENU_PAGE_SIZE, sort);
        Page<MonAn> items = (nhomMonAnId == null || nhomMonAnId.isBlank())
                ? monAnRepository.findByIsAvailableTrueAndNhomMonAn_IsActiveTrue(pageable)
                : monAnRepository.findByIsAvailableTrueAndNhomMonAn_IdAndNhomMonAn_IsActiveTrue(nhomMonAnId, pageable);
        return BaseResponse.success(items.map(monAnMapper::toResponse));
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
