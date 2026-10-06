package com.dev.backend.service.impl;

import com.dev.backend.constant.enums.TableReservationStatus;
import com.dev.backend.dto.request.BanAnAvailabilityRequest;
import com.dev.backend.dto.request.DatBanRequest;
import com.dev.backend.dto.response.BaseResponse;
import com.dev.backend.dto.response.DatBanResponse;
import com.dev.backend.entity.BanAn;
import com.dev.backend.entity.DatBan;
import com.dev.backend.entity.NguoiDung;
import com.dev.backend.repository.BanAnRepository;
import com.dev.backend.repository.DatBanRepository;
import com.dev.backend.repository.NguoiDungRepository;
import com.dev.backend.service.BanAnService;
import com.dev.backend.service.DatBanService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class DatBanServiceImpl implements DatBanService {

    private static final int NO_SHOW_GRACE_MINUTES = 30;
    private static final int DEFAULT_RESERVATION_HOURS = 2;

    private static final String SLOT_CONFLICT_MESSAGE =
            "Bàn này không còn khả dụng trong khung giờ đã chọn.";

    private static final Map<TableReservationStatus, List<TableReservationStatus>> ALLOWED_TRANSITIONS =
            new EnumMap<>(TableReservationStatus.class);

    static {
        ALLOWED_TRANSITIONS.put(TableReservationStatus.CONFIRMED,
                List.of(TableReservationStatus.SEATED, TableReservationStatus.CANCELLED, TableReservationStatus.NO_SHOW));
        ALLOWED_TRANSITIONS.put(TableReservationStatus.SEATED, List.of(TableReservationStatus.COMPLETED));
        ALLOWED_TRANSITIONS.put(TableReservationStatus.COMPLETED, List.of());
        ALLOWED_TRANSITIONS.put(TableReservationStatus.CANCELLED, List.of());
        ALLOWED_TRANSITIONS.put(TableReservationStatus.NO_SHOW, List.of());
    }

    private final DatBanRepository datBanRepository;
    private final BanAnRepository banAnRepository;
    private final NguoiDungRepository nguoiDungRepository;
    private final BanAnService banAnService;

    @Override
    @Transactional
    public BaseResponse<DatBanResponse> createReservation(DatBanRequest request, String nguoiDungId) {
        BaseResponse<DatBanResponse> invalid = validateRequest(request);
        if (invalid != null) {
            return invalid;
        }

        BanAn banAn = banAnRepository.findById(request.getBanAnId()).orElse(null);
        if (banAn == null) {
            return BaseResponse.error(404, "Khong tim thay ban an");
        }
        if (!Boolean.TRUE.equals(banAn.getIsActive())) {
            return BaseResponse.error(400, "Ban an khong hoat dong");
        }
        if (banAn.getCapacity() < request.getPartySize()) {
            return BaseResponse.error(400, "Sức chứa của bàn không đủ cho số khách");
        }
        LocalTime slotEnd = calculateSlotEnd(request.getSlotStart());

        BanAnAvailabilityRequest availabilityRequest = BanAnAvailabilityRequest.builder()
                .reservationDate(request.getReservationDate())
                .slotStart(request.getSlotStart())
                .slotEnd(slotEnd)
                .partySize(request.getPartySize())
                .build();

        if (!banAnService.isTableAvailable(banAn.getId(), availabilityRequest)) {
            return BaseResponse.error(409, SLOT_CONFLICT_MESSAGE);
        }

        DatBan datBan = DatBan.builder()
                .nguoiDung(resolveNguoiDung(nguoiDungId))
                .banAn(banAn)
                .reservationDate(request.getReservationDate())
                .slotStart(request.getSlotStart())
                .slotEnd(slotEnd)
                .partySize(request.getPartySize())
                .contactName(trimToNull(request.getContactName()))
                .contactPhone(trimToNull(request.getContactPhone()))
                .status(TableReservationStatus.CONFIRMED)
                .note(trimToNull(request.getNote()))
                .build();

        DatBan saved = datBanRepository.saveAndFlush(datBan);
        return BaseResponse.<DatBanResponse>builder()
                .code(201)
                .msg("Tạo đặt bàn thành công")
                .data(toResponse(saved))
                .build();
    }

    @Override
    @Transactional
    public BaseResponse<DatBanResponse> cancelReservation(String id, String nguoiDungId) {
        DatBan datBan = datBanRepository.findById(id).orElse(null);
        if (datBan == null) {
            return BaseResponse.error(404, "Khong tim thay reservation");
        }
        if (datBan.getNguoiDung() != null
                && nguoiDungId != null
                && !datBan.getNguoiDung().getId().equals(nguoiDungId)) {
            return BaseResponse.error(403, "Ban khong co quyen huy reservation nay");
        }
        if (datBan.getStatus() != TableReservationStatus.CONFIRMED) {
            return BaseResponse.error(400, "Chi reservation CONFIRMED moi duoc huy trong UC12");
        }

        datBan.setStatus(TableReservationStatus.CANCELLED);
        return BaseResponse.success(toResponse(datBanRepository.save(datBan)));
    }

    @Override
    @Transactional(readOnly = true)
    public BaseResponse<Page<DatBanResponse>> getStaffReservations(
            LocalDate reservationDate,
            TableReservationStatus status,
            String keyword,
            Pageable pageable) {
        LocalDate targetDate = reservationDate != null ? reservationDate : LocalDate.now();
        String normalizedKeyword = trimToNull(keyword);
        Page<DatBanResponse> reservations = datBanRepository.findStaffReservationsPage(
                        targetDate,
                        status,
                        normalizedKeyword,
                        pageable)
                .map(this::toResponse);
        return BaseResponse.success(reservations);
    }

    @Override
    @Transactional
    public BaseResponse<DatBanResponse> updateReservationStatus(String id, TableReservationStatus targetStatus) {
        if (targetStatus == null) {
            return BaseResponse.error(400, "Trang thai dich khong duoc de trong");
        }

        DatBan datBan = datBanRepository.findById(id).orElse(null);
        if (datBan == null) {
            return BaseResponse.error(404, "Khong tim thay reservation");
        }

        TableReservationStatus currentStatus = datBan.getStatus();
        if (!ALLOWED_TRANSITIONS.getOrDefault(currentStatus, List.of()).contains(targetStatus)) {
            return BaseResponse.error(422, "Khong the chuyen reservation tu " + currentStatus + " sang " + targetStatus);
        }
        if (targetStatus == TableReservationStatus.NO_SHOW && !isNoShowWindowReached(datBan)) {
            return BaseResponse.error(422, "Chi duoc danh dau NO_SHOW sau "
                    + NO_SHOW_GRACE_MINUTES + " phut ke tu gio bat dau reservation.");
        }

        datBan.setStatus(targetStatus);
        return BaseResponse.success(toResponse(datBanRepository.save(datBan)));
    }

    @Override
    @Transactional
    public BaseResponse<DatBanResponse> changeTable(String id, String banAnId) {
        if (banAnId == null || banAnId.isBlank()) {
            return BaseResponse.error(400, "Ban moi khong duoc de trong");
        }

        DatBan datBan = datBanRepository.findById(id).orElse(null);
        if (datBan == null) {
            return BaseResponse.error(404, "Khong tim thay reservation");
        }
        if (datBan.getStatus() != TableReservationStatus.CONFIRMED
                && datBan.getStatus() != TableReservationStatus.SEATED) {
            return BaseResponse.error(422, "Chi reservation CONFIRMED hoac SEATED moi duoc doi ban");
        }
        if (datBan.getBanAn() != null && banAnId.equals(datBan.getBanAn().getId())) {
            return BaseResponse.success(toResponse(datBan));
        }

        BanAn newTable = banAnRepository.findById(banAnId).orElse(null);
        if (newTable == null || !Boolean.TRUE.equals(newTable.getIsActive())) {
            return BaseResponse.error(404, "Khong tim thay ban moi dang hoat dong");
        }
        if (newTable.getCapacity() < datBan.getPartySize()) {
            return BaseResponse.error(400, "Suc chua cua ban moi khong du cho so khach");
        }

        BanAnAvailabilityRequest availabilityRequest = BanAnAvailabilityRequest.builder()
                .reservationDate(datBan.getReservationDate())
                .slotStart(datBan.getSlotStart())
                .slotEnd(datBan.getSlotEnd())
                .partySize(datBan.getPartySize())
                .build();
        if (!banAnService.isTableAvailable(newTable.getId(), availabilityRequest)) {
            return BaseResponse.error(409, "Ban moi khong kha dung trong khung gio cua reservation.");
        }

        datBan.setBanAn(newTable);
        return BaseResponse.success(toResponse(datBanRepository.saveAndFlush(datBan)));
    }

    private BaseResponse<DatBanResponse> validateRequest(DatBanRequest request) {
        if (request == null) {
            return BaseResponse.error(400, "Thông tin đặt bàn không được để trống");
        }
        if (request.getBanAnId() == null || request.getBanAnId().isBlank()) {
            return BaseResponse.error(400, "Bàn ăn không được để trống");
        }
        if (request.getReservationDate() == null) {
            return BaseResponse.error(400, "Ngày đặt bàn không được để trống");
        }
        if (request.getSlotStart() == null) {
            return BaseResponse.error(400, "Thời gian bắt đầu không được để trống");
        }
        if (!LocalDateTime.of(request.getReservationDate(), request.getSlotStart()).isAfter(LocalDateTime.now())) {
            return BaseResponse.error(400, "Thời gian bắt đầu phải lớn hơn thời gian hiện tại.");
        }
        if (request.getPartySize() == null || request.getPartySize() <= 0) {
            return BaseResponse.error(400, "Số lượng khách phải lớn hơn 0");
        }
        if (request.getContactName() == null || request.getContactName().isBlank()) {
            return BaseResponse.error(400, "Tên liên hệ không được để trống");
        }
        String phone = trimToNull(request.getContactPhone());
        if (phone != null && !phone.matches("^[0-9+()\\s.-]{8,20}$")) {
            return BaseResponse.error(400, "Số điện thoại không hợp lệ");
        }
        return null;
    }

    private LocalTime calculateSlotEnd(LocalTime slotStart) {
        return slotStart.plusHours(DEFAULT_RESERVATION_HOURS);
    }

    private boolean isNoShowWindowReached(DatBan datBan) {
        LocalDateTime threshold = LocalDateTime.of(datBan.getReservationDate(), datBan.getSlotStart())
                .plusMinutes(NO_SHOW_GRACE_MINUTES);
        return !LocalDateTime.now().isBefore(threshold);
    }

    private NguoiDung resolveNguoiDung(String nguoiDungId) {
        if (nguoiDungId == null || nguoiDungId.isBlank()) {
            return null;
        }
        return nguoiDungRepository.findById(nguoiDungId).orElse(null);
    }

    private DatBanResponse toResponse(DatBan datBan) {
        BanAn banAn = datBan.getBanAn();
        return DatBanResponse.builder()
                .id(datBan.getId())
                .banAnId(banAn.getId())
                .tableNumber(banAn.getTableNumber())
                .capacity(banAn.getCapacity())
                .zone(banAn.getZone())
                .reservationDate(datBan.getReservationDate())
                .slotStart(datBan.getSlotStart())
                .slotEnd(datBan.getSlotEnd())
                .partySize(datBan.getPartySize())
                .contactName(datBan.getContactName())
                .contactPhone(datBan.getContactPhone())
                .status(datBan.getStatus())
                .note(datBan.getNote())
                .createdAt(datBan.getCreatedAt())
                .activeSlot(datBan.getActiveSlot())
                .build();
    }

    private String trimToNull(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.trim();
    }
}
