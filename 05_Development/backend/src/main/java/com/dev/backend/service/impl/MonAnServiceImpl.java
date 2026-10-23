package com.dev.backend.service.impl;

import com.dev.backend.dto.request.MonAnRequest;
import com.dev.backend.dto.request.NhomMonAnRequest;
import com.dev.backend.dto.response.BaseResponse;
import com.dev.backend.dto.response.MonAnResponse;
import com.dev.backend.dto.response.NhomMonAnResponse;
import com.dev.backend.entity.MonAn;
import com.dev.backend.entity.NhomMonAn;
import com.dev.backend.mapper.MonAnMapper;
import com.dev.backend.mapper.NhomMonAnMapper;
import com.dev.backend.repository.ChiTietDonMonRepository;
import com.dev.backend.repository.MonAnRepository;
import com.dev.backend.repository.NhomMonAnRepository;
import com.dev.backend.service.MonAnService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

@Service
@RequiredArgsConstructor
public class MonAnServiceImpl implements MonAnService {

    private static final int MENU_PAGE_SIZE = 9;
    private static final BigDecimal MAX_MENU_PRICE = new BigDecimal("9999999999999");
    private static final String INVALID_PRICE_MESSAGE = "Giá món phải là số nguyên lớn hơn 0.";

    private final NhomMonAnRepository nhomMonAnRepository;
    private final MonAnRepository monAnRepository;
    private final ChiTietDonMonRepository chiTietDonMonRepository;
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
    public BaseResponse<List<NhomMonAnResponse>> getAdminCategories() {
        List<NhomMonAn> categories = nhomMonAnRepository.findAllByOrderBySortOrderAscNameAsc();
        return BaseResponse.success(categories.stream().map(nhomMonAnMapper::toResponse).toList());
    }

    @Override
    @Transactional
    public BaseResponse<NhomMonAnResponse> createCategory(NhomMonAnRequest request) {
        String name = request.getName().trim();
        if (nhomMonAnRepository.existsByName(name)) {
            return BaseResponse.error(400, "Tên nhóm món đã tồn tại");
        }

        NhomMonAn category = NhomMonAn.builder()
                .name(name)
                .sortOrder(request.getSortOrder() != null ? request.getSortOrder() : 0)
                .isActive(request.getIsActive() == null || Boolean.TRUE.equals(request.getIsActive()))
                .build();

        return BaseResponse.<NhomMonAnResponse>builder()
                .code(201)
                .msg("Tạo nhóm món thành công")
                .data(nhomMonAnMapper.toResponse(nhomMonAnRepository.save(category)))
                .build();
    }

    @Override
    @Transactional
    public BaseResponse<NhomMonAnResponse> updateCategory(String id, NhomMonAnRequest request) {
        NhomMonAn category = nhomMonAnRepository.findById(id).orElse(null);
        if (category == null) {
            return BaseResponse.error(404, "Không tìm thấy nhóm món");
        }

        String name = request.getName().trim();
        if (nhomMonAnRepository.existsByNameAndIdNot(name, id)) {
            return BaseResponse.error(400, "Tên nhóm món đã được dùng cho nhóm khác");
        }

        category.setName(name);
        category.setSortOrder(request.getSortOrder() != null ? request.getSortOrder() : 0);
        if (request.getIsActive() != null) {
            category.setIsActive(request.getIsActive());
        }

        return BaseResponse.success(nhomMonAnMapper.toResponse(nhomMonAnRepository.save(category)));
    }

    @Override
    @Transactional
    public BaseResponse<Void> deleteCategory(String id) {
        NhomMonAn category = nhomMonAnRepository.findById(id).orElse(null);
        if (category == null) {
            return BaseResponse.error(404, "Không tìm thấy nhóm món");
        }
        if (monAnRepository.existsByNhomMonAn_Id(id)) {
            return BaseResponse.error(400, "Nhóm món đã có món ăn liên quan nên không thể xóa. Hãy ngừng sử dụng nhóm món này thay vì xóa.");
        }

        nhomMonAnRepository.delete(category);
        return BaseResponse.<Void>builder()
                .code(200)
                .msg("Xóa nhóm món thành công")
                .build();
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
            return BaseResponse.error(404, "Không tìm thấy món ăn đang khả dụng.");
        }
        return BaseResponse.success(monAnMapper.toResponse(item));
    }

    @Override
    @Transactional(readOnly = true)
    public BaseResponse<Page<MonAnResponse>> getAdminItems(String keyword, String groupId, int page, int size) {
        Pageable pageable = PageRequest.of(page, sanitizePageSize(size));
        Page<MonAn> items = monAnRepository.searchAdminItems(trimToNull(keyword), trimToNull(groupId), pageable);
        return BaseResponse.success(items.map(monAnMapper::toResponse));
    }

    @Override
    @Transactional
    public BaseResponse<MonAnResponse> createItem(MonAnRequest request) {
        BaseResponse<MonAnResponse> invalidPrice = validatePrice(request.getPrice());
        if (invalidPrice != null) {
            return invalidPrice;
        }

        NhomMonAn category = resolveCategory(request.getNhomMonAnId());
        if (category == null) {
            return BaseResponse.error(404, "Không tìm thấy nhóm món");
        }

        String code = request.getCode().trim();
        if (monAnRepository.existsByCode(code)) {
            return BaseResponse.error(400, "Mã món đã tồn tại");
        }

        MonAn item = MonAn.builder()
                .nhomMonAn(category)
                .code(code)
                .name(request.getName().trim())
                .description(trimToNull(request.getDescription()))
                .price(request.getPrice())
                .imageUrl(trimToNull(request.getImageUrl()))
                .prepMinutes(request.getPrepMinutes())
                .isAvailable(request.getIsAvailable() == null || Boolean.TRUE.equals(request.getIsAvailable()))
                .build();

        return BaseResponse.<MonAnResponse>builder()
                .code(201)
                .msg("Tạo món ăn thành công")
                .data(monAnMapper.toResponse(monAnRepository.save(item)))
                .build();
    }

    @Override
    @Transactional
    public BaseResponse<MonAnResponse> updateItem(String id, MonAnRequest request) {
        MonAn item = monAnRepository.findById(id).orElse(null);
        if (item == null) {
            return BaseResponse.error(404, "Không tìm thấy món ăn");
        }

        BaseResponse<MonAnResponse> invalidPrice = validatePrice(request.getPrice());
        if (invalidPrice != null) {
            return invalidPrice;
        }

        NhomMonAn category = resolveCategory(request.getNhomMonAnId());
        if (category == null) {
            return BaseResponse.error(404, "Không tìm thấy nhóm món");
        }

        String code = request.getCode().trim();
        if (monAnRepository.existsByCodeAndIdNot(code, id)) {
            return BaseResponse.error(400, "Mã món đã được dùng cho món khác");
        }

        item.setNhomMonAn(category);
        item.setCode(code);
        item.setName(request.getName().trim());
        item.setDescription(trimToNull(request.getDescription()));
        item.setPrice(request.getPrice());
        item.setImageUrl(trimToNull(request.getImageUrl()));
        item.setPrepMinutes(request.getPrepMinutes());
        if (request.getIsAvailable() != null) {
            item.setIsAvailable(request.getIsAvailable());
        }

        return BaseResponse.success(monAnMapper.toResponse(monAnRepository.save(item)));
    }

    @Override
    @Transactional
    public BaseResponse<Void> deleteItem(String id) {
        MonAn item = monAnRepository.findById(id).orElse(null);
        if (item == null) {
            return BaseResponse.error(404, "Không tìm thấy món ăn");
        }
        if (chiTietDonMonRepository.existsByMonAn_Id(id)) {
            return BaseResponse.error(400, "Món ăn đã có trong đơn cũ nên không thể xóa. Hãy ngừng bán món ăn này thay vì xóa.");
        }

        monAnRepository.delete(item);
        return BaseResponse.<Void>builder()
                .code(200)
                .msg("Xóa món ăn thành công")
                .build();
    }

    private NhomMonAn resolveCategory(String id) {
        if (id == null || id.isBlank()) {
            return null;
        }
        return nhomMonAnRepository.findById(id).orElse(null);
    }

    private BaseResponse<MonAnResponse> validatePrice(BigDecimal price) {
        if (price == null
                || price.signum() <= 0
                || price.stripTrailingZeros().scale() > 0
                || price.compareTo(MAX_MENU_PRICE) > 0) {
            return BaseResponse.error(400, INVALID_PRICE_MESSAGE);
        }
        return null;
    }

    private String trimToNull(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.trim();
    }

    private int sanitizePageSize(int size) {
        if (size <= 0) {
            return MENU_PAGE_SIZE;
        }
        return Math.min(size, 100);
    }
}
