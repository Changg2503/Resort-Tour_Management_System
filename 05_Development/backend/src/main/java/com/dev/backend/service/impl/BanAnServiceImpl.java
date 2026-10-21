package com.dev.backend.service.impl;

import com.dev.backend.constant.enums.TableReservationStatus;
import com.dev.backend.dto.request.BanAnAvailabilityRequest;
import com.dev.backend.dto.request.BanAnRequest;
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
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.function.Function;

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

    /** @trace UC12 - Chỉ công khai tên khu vực hợp lệ từ bàn đang hoạt động. */
    @Override
    @Transactional(readOnly = true)
    public BaseResponse<List<String>> getActiveZones() {
        List<String> zones = banAnRepository.findByIsActiveTrueOrderByTableNumberAsc().stream()
                .map(BanAn::getZone)
                .map(this::trimToNull)
                .filter(java.util.Objects::nonNull)
                .collect(java.util.stream.Collectors.toMap(
                        zone -> zone.toLowerCase(Locale.ROOT),
                        Function.identity(),
                        (existing, ignored) -> existing,
                        LinkedHashMap::new))
                .values().stream()
                .sorted(Comparator.comparing(String::toLowerCase))
                .toList();
        return BaseResponse.success(zones);
    }

    @Override
    @Transactional(readOnly = true)
    public BaseResponse<List<BanAnResponse>> getAdminTables() {
        return BaseResponse.success(banAnRepository.findAllByOrderByTableNumberAsc()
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

        String preferredZone = trimToNull(request.getPreferredZone());
        List<BanAnResponse> data = tables.stream()
            .filter(table -> preferredZone == null
                || preferredZone.equalsIgnoreCase(trimToNull(table.getZone())))
            .map(banAnMapper::toResponse)
            .toList();
        BaseResponse<List<BanAnResponse>> response = BaseResponse.success(data);
        if (data.isEmpty()) {
            response.setMsg("Không có bàn phù hợp");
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

    @Override
    @Transactional
    public BaseResponse<BanAnResponse> createTable(BanAnRequest request) {
        String tableNumber = request.getTableNumber().trim();
        if (banAnRepository.existsByTableNumber(tableNumber)) {
            return BaseResponse.error(400, "Số bàn đã tồn tại");
        }

        BanAn banAn = BanAn.builder()
            .tableNumber(tableNumber)
            .capacity(request.getCapacity())
            .zone(trimToNull(request.getZone()))
            .isActive(request.getIsActive() == null || Boolean.TRUE.equals(request.getIsActive()))
            .build();

        return BaseResponse.<BanAnResponse>builder()
            .code(201)
            .msg("Tạo bàn ăn thành công")
            .data(banAnMapper.toResponse(banAnRepository.save(banAn)))
            .build();
    }

    @Override
    @Transactional
    public BaseResponse<BanAnResponse> updateTable(String id, BanAnRequest request) {
        BanAn banAn = banAnRepository.findById(id).orElse(null);
        if (banAn == null) {
            return BaseResponse.error(404, "Không tìm thấy bàn ăn");
        }

        String tableNumber = request.getTableNumber().trim();
        if (banAnRepository.existsByTableNumberAndIdNot(tableNumber, id)) {
            return BaseResponse.error(400, "Số bàn đã được dùng cho bàn khác");
        }

        banAn.setTableNumber(tableNumber);
        banAn.setCapacity(request.getCapacity());
        banAn.setZone(trimToNull(request.getZone()));
        if (request.getIsActive() != null) {
            banAn.setIsActive(request.getIsActive());
        }

        return BaseResponse.success(banAnMapper.toResponse(banAnRepository.save(banAn)));
    }

    @Override
    @Transactional
    public BaseResponse<Void> deleteTable(String id) {
        BanAn banAn = banAnRepository.findById(id).orElse(null);
        if (banAn == null) {
            return BaseResponse.error(404, "Không tìm thấy bàn ăn");
        }
        if (datBanRepository.existsByBanAn_Id(id)) {
            return BaseResponse.error(400, "Bàn ăn đã có lịch sử đặt bàn, không thể xóa. Hãy cập nhật isActive=false để ngừng sử dụng");
        }

        banAnRepository.delete(banAn);
        return BaseResponse.<Void>builder()
            .code(200)
            .msg("Xóa bàn ăn thành công")
            .build();
    }

    private BaseResponse<List<BanAnResponse>> validateAvailabilityRequest(BanAnAvailabilityRequest request) {
        if (request == null) {
            return BaseResponse.error(400, "Thông tin kiểm tra bàn không được để trống");
        }
        if (request.getReservationDate() == null) {
            return BaseResponse.error(400, "Ngày đặt bàn không được để trống");
        }
        if (request.getSlotStart() == null) {
            return BaseResponse.error(400, "Thời gian bắt đầu không được để trống");
        }
        if (request.getSlotEnd() == null) {
            request.setSlotEnd(request.getSlotStart().plusHours(2));
        }
        if (request.getPartySize() == null || request.getPartySize() <= 0) {
            return BaseResponse.error(400, "Số lượng khách phải lớn hơn 0");
        }
        return null;
    }

    private String trimToNull(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.trim();
    }
}
