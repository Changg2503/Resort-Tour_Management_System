package com.dev.backend.service.entities;

import com.dev.backend.dto.request.BaseFilterRequest;
import com.dev.backend.dto.request.TourRequest;
import com.dev.backend.dto.response.BaseResponse;
import com.dev.backend.dto.response.BaseResponsePaging;
import com.dev.backend.dto.response.TourResponse;
import com.dev.backend.entity.Tour;
import com.dev.backend.exception.customize.CommonException;
import com.dev.backend.mapper.TourMapper;
import com.dev.backend.repository.TourRepository;
import com.dev.backend.service.impl.BaseServiceImpl;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;

@Service
public class TourService extends BaseServiceImpl<Tour, String> {

    private final TourRepository tourRepository;
    private final TourMapper tourMapper;

    @PersistenceContext
    private EntityManager entityManager;

    public TourService(TourRepository tourRepository, TourMapper tourMapper) {
        super(tourRepository);
        this.tourRepository = tourRepository;
        this.tourMapper = tourMapper;
    }

    @Override
    protected EntityManager getEntityManager() {
        return entityManager;
    }

    // ─── PUBLIC: Danh sách tour (phân trang, filter) ───
    @Transactional(readOnly = true)
    public BaseResponse<BaseResponsePaging<TourResponse>> getTourList(BaseFilterRequest request) {
        Page<Tour> page = filter(request);

        List<TourResponse> items = page.getContent().stream()
                .map(tourMapper::toResponse)
                .toList();

        BaseResponsePaging<TourResponse> paging = BaseResponsePaging.<TourResponse>builder()
                .data(items)
                .page(page.getNumber())
                .size(page.getSize())
                .total(page.getTotalElements())
                .build();

        return BaseResponse.<BaseResponsePaging<TourResponse>>builder()
                .code(200)
                .msg("Thành công")
                .data(paging)
                .build();
    }

    // ─── PUBLIC: Chi tiết 1 tour ───
    @Transactional(readOnly = true)
    public BaseResponse<TourResponse> getTourDetail(String id) {
        Tour tour = getOne(id).orElse(null);
        if (tour == null) {
            return BaseResponse.<TourResponse>builder()
                    .code(404)
                    .msg("Không tìm thấy tour")
                    .build();
        }

        return BaseResponse.<TourResponse>builder()
                .code(200)
                .msg("Thành công")
                .data(tourMapper.toResponse(tour))
                .build();
    }

    // ─── ADMIN: Tạo tour mới ───
    @PreAuthorize("hasRole('ADMIN')")
    @Transactional
    public BaseResponse<TourResponse> createTour(TourRequest request) {
        if (tourRepository.existsByCode(request.getCode())) {
            throw new CommonException(HttpStatus.CONFLICT, "Mã tour đã tồn tại: " + request.getCode());
        }

        Tour tour = tourMapper.toEntity(request);
        tour = create(tour);

        return BaseResponse.<TourResponse>builder()
                .code(201)
                .msg("Tạo tour thành công")
                .data(tourMapper.toResponse(tour))
                .build();
    }

    // ─── ADMIN: Cập nhật tour (partial update) ───
    @PreAuthorize("hasRole('ADMIN')")
    @Transactional
    public BaseResponse<TourResponse> updateTour(String id, Map<String, Object> updates) {
        // Nếu update code, kiểm tra trùng với tour khác
        if (updates.containsKey("code")) {
            String newCode = (String) updates.get("code");
            tourRepository.findByCode(newCode).ifPresent(existing -> {
                if (!existing.getId().equals(id)) {
                    throw new CommonException(HttpStatus.CONFLICT,
                            "Mã tour đã tồn tại: " + newCode);
                }
            });
        }

        Tour updated = updateFromMap(id, updates);

        return BaseResponse.<TourResponse>builder()
                .code(200)
                .msg("Cập nhật tour thành công")
                .data(tourMapper.toResponse(updated))
                .build();
    }

    // ─── ADMIN: Xoá tour ───
    @PreAuthorize("hasRole('ADMIN')")
    @Transactional
    public BaseResponse<Void> deleteTour(String id) {
        if (!exists(id)) {
            return BaseResponse.<Void>builder()
                    .code(404)
                    .msg("Không tìm thấy tour")
                    .build();
        }

        delete(id);

        return BaseResponse.<Void>builder()
                .code(200)
                .msg("Xoá tour thành công")
                .build();
    }
}
