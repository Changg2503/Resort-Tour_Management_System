package com.dev.backend.service.impl;

import com.dev.backend.constant.enums.TableReservationStatus;
import com.dev.backend.dto.request.BanAnAvailabilityRequest;
import com.dev.backend.dto.response.BanAnResponse;
import com.dev.backend.dto.response.BaseResponse;
import com.dev.backend.entity.BanAn;
import com.dev.backend.mapper.BanAnMapper;
import com.dev.backend.repository.BanAnRepository;
import com.dev.backend.repository.DatBanRepository;
import com.dev.backend.service.BanAnService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class BanAnServiceImpl implements BanAnService {

    private static final List<TableReservationStatus> OCCUPYING_STATUSES = List.of(
            TableReservationStatus.CONFIRMED,
            TableReservationStatus.SEATED
    );

    private final BanAnRepository banAnRepository;
    private final DatBanRepository datBanRepository;
    private final BanAnMapper banAnMapper;

    @Override
    @Transactional(readOnly = true)
    public BaseResponse<List<BanAnResponse>> getActiveTables() {
        return BaseResponse.success(banAnRepository.findByIsActiveTrueOrderByTableNumberAsc()
                .stream()
                .map(banAnMapper::toResponse)
                .toList());
    }

    @Override
    @Transactional(readOnly = true)
    public BaseResponse<List<BanAnResponse>> getAvailableTables(BanAnAvailabilityRequest request) {
        BaseResponse<List<BanAnResponse>> invalid = validateAvailabilityRequest(request);
        if (invalid != null) {
            return invalid;
        }

        List<String> occupiedIds = datBanRepository.findOccupiedTableIds(
                request.getReservationDate(),
                request.getSlotStart(),
                request.getSlotEnd(),
                OCCUPYING_STATUSES);

        List<BanAn> tables = occupiedIds.isEmpty()
                ? banAnRepository.findByIsActiveTrueAndCapacityGreaterThanEqualOrderByCapacityAscTableNumberAsc(request.getPartySize())
                : banAnRepository.findByIsActiveTrueAndCapacityGreaterThanEqualAndIdNotInOrderByCapacityAscTableNumberAsc(
                request.getPartySize(),
                occupiedIds);

        List<BanAnResponse> data = tables.stream().map(banAnMapper::toResponse).toList();
        BaseResponse<List<BanAnResponse>> response = BaseResponse.success(data);
        if (data.isEmpty()) {
            response.setMsg("Khong co ban phu hop");
        }
        return response;
    }

    @Override
    @Transactional(readOnly = true)
    public boolean isTableAvailable(String banAnId, BanAnAvailabilityRequest request) {
        if (banAnId == null || banAnId.isBlank() || validateAvailabilityRequest(request) != null) {
            return false;
        }
        List<String> occupiedIds = datBanRepository.findOccupiedTableIds(
                request.getReservationDate(),
                request.getSlotStart(),
                request.getSlotEnd(),
                OCCUPYING_STATUSES);
        return !occupiedIds.contains(banAnId);
    }

    private BaseResponse<List<BanAnResponse>> validateAvailabilityRequest(BanAnAvailabilityRequest request) {
        if (request == null) {
            return BaseResponse.error(400, "Thong tin kiem tra ban khong duoc de trong");
        }
        if (request.getReservationDate() == null) {
            return BaseResponse.error(400, "Ngay dat ban khong duoc de trong");
        }
        if (request.getSlotStart() == null || request.getSlotEnd() == null) {
            return BaseResponse.error(400, "Thoi gian bat dau va ket thuc khong duoc de trong");
        }
        if (!request.getSlotStart().isBefore(request.getSlotEnd())) {
            return BaseResponse.error(400, "Thoi gian bat dau phai nho hon thoi gian ket thuc");
        }
        if (request.getPartySize() == null || request.getPartySize() <= 0) {
            return BaseResponse.error(400, "So luong khach phai lon hon 0");
        }
        return null;
    }
}
