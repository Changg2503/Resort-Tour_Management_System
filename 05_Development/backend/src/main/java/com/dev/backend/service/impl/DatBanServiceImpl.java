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
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class DatBanServiceImpl implements DatBanService {

    private static final int NO_SHOW_GRACE_MINUTES = 30;

    private static final String SLOT_CONFLICT_MESSAGE =
            "Ban nay vua duoc dat trong khung gio da chon. Vui long chon ban hoac thoi gian khac.";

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
            return BaseResponse.error(400, "Suc chua cua ban khong du cho so khach");
        }

        BanAnAvailabilityRequest availabilityRequest = BanAnAvailabilityRequest.builder()
                .reservationDate(request.getReservationDate())
                .slotStart(request.getSlotStart())
                .slotEnd(request.getSlotEnd())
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
                .slotEnd(request.getSlotEnd())
                .partySize(request.getPartySize())
                .contactName(trimToNull(request.getContactName()))
                .contactPhone(trimToNull(request.getContactPhone()))
                .status(TableReservationStatus.CONFIRMED)
                .note(trimToNull(request.getNote()))
                .build();

        DatBan saved = datBanRepository.saveAndFlush(datBan);
        return BaseResponse.<DatBanResponse>builder()
                .code(201)
                .msg("Dat ban thanh cong")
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
    public BaseResponse<List<DatBanResponse>> getStaffReservations(LocalDate reservationDate, TableReservationStatus status) {
        LocalDate targetDate = reservationDate != null ? reservationDate : LocalDate.now();
        List<DatBan> reservations = status == null
                ? datBanRepository.findByReservationDateOrderBySlotStartAsc(targetDate)
                : datBanRepository.findByReservationDateAndStatusOrderBySlotStartAsc(targetDate, status);
        return BaseResponse.success(reservations.stream().map(this::toResponse).toList());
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

    @Override
    @Transactional
    public BaseResponse<DatBanResponse> createWalkInReservation(DatBanRequest request, String nguoiDungId) {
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
            return BaseResponse.error(400, "Suc chua cua ban khong du cho so khach");
        }

        BanAnAvailabilityRequest availabilityRequest = BanAnAvailabilityRequest.builder()
                .reservationDate(request.getReservationDate())
                .slotStart(request.getSlotStart())
                .slotEnd(request.getSlotEnd())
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
                .slotEnd(request.getSlotEnd())
                .partySize(request.getPartySize())
                .contactName(trimToNull(request.getContactName()))
                .contactPhone(trimToNull(request.getContactPhone()))
                .status(TableReservationStatus.SEATED)
                .note(trimToNull(request.getNote()))
                .build();

        DatBan saved = datBanRepository.saveAndFlush(datBan);
        return BaseResponse.<DatBanResponse>builder()
                .code(201)
                .msg("Tao walk-in va seat khach thanh cong")
                .data(toResponse(saved))
                .build();
    }

    private BaseResponse<DatBanResponse> validateRequest(DatBanRequest request) {
        if (request == null) {
            return BaseResponse.error(400, "Thong tin dat ban khong duoc de trong");
        }
        if (request.getBanAnId() == null || request.getBanAnId().isBlank()) {
            return BaseResponse.error(400, "Ban an khong duoc de trong");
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
        if (request.getContactName() == null || request.getContactName().isBlank()) {
            return BaseResponse.error(400, "Ten lien he khong duoc de trong");
        }
        return null;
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
