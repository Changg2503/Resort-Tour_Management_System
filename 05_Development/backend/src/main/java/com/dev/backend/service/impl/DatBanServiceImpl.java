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
import com.dev.backend.service.BookingEmailService;
import com.dev.backend.service.DatBanService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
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
    private static final int NOTE_MAX_LENGTH = 300;
    private static final String CANCELLATION_NOTE_PREFIX = "Lý do hủy: ";

    private static final String SLOT_CONFLICT_MESSAGE = "Bàn này không còn khả dụng trong khung giờ đã chọn.";

    private static final Map<TableReservationStatus, List<TableReservationStatus>> ALLOWED_TRANSITIONS = new EnumMap<>(
            TableReservationStatus.class);

    static {
        ALLOWED_TRANSITIONS.put(TableReservationStatus.PENDING, List.of(TableReservationStatus.CANCELLED));
        ALLOWED_TRANSITIONS.put(TableReservationStatus.CONFIRMED,
                List.of(TableReservationStatus.SEATED, TableReservationStatus.NO_SHOW));
        ALLOWED_TRANSITIONS.put(TableReservationStatus.SEATED, List.of(TableReservationStatus.COMPLETED));
        ALLOWED_TRANSITIONS.put(TableReservationStatus.COMPLETED, List.of());
        ALLOWED_TRANSITIONS.put(TableReservationStatus.CANCELLED, List.of());
        ALLOWED_TRANSITIONS.put(TableReservationStatus.NO_SHOW, List.of());
    }

    private final DatBanRepository datBanRepository;
    private final BanAnRepository banAnRepository;
    private final NguoiDungRepository nguoiDungRepository;
    private final BanAnService banAnService;
    private final BookingEmailService bookingEmailService;

    @Override
    @Transactional
    public BaseResponse<DatBanResponse> createReservation(DatBanRequest request, String nguoiDungId) {
        return createReservation(request, nguoiDungId, true);
    }

    @Override
    @Transactional
    public BaseResponse<DatBanResponse> createReservation(
            DatBanRequest request,
            String nguoiDungId,
            boolean staffRequest) {
        BaseResponse<DatBanResponse> invalid = validateRequest(request, staffRequest);
        if (invalid != null) {
            return invalid;
        }

        String preferredZone = trimToNull(request.getPreferredZone());
        BanAn banAn = null;
        if (staffRequest) {
            banAn = banAnRepository.findById(request.getBanAnId()).orElse(null);
            if (banAn == null) {
                return BaseResponse.error(404, "Không tìm thấy bàn ăn");
            }
            if (!Boolean.TRUE.equals(banAn.getIsActive())) {
                return BaseResponse.error(400, "Bàn ăn không hoạt động");
            }
            if (banAn.getCapacity() < request.getPartySize()) {
                return BaseResponse.error(400, "Sức chứa của bàn không đủ cho số khách");
            }
            if (preferredZone != null && !preferredZone.equalsIgnoreCase(trimToNull(banAn.getZone()))) {
                return BaseResponse.error(400, "Bàn không thuộc khu vực đã chọn");
            }
        }
        LocalTime slotEnd = calculateSlotEnd(request.getSlotStart());

        BanAnAvailabilityRequest availabilityRequest = BanAnAvailabilityRequest.builder()
                .reservationDate(request.getReservationDate())
                .slotStart(request.getSlotStart())
                .slotEnd(slotEnd)
                .partySize(request.getPartySize())
                .preferredZone(preferredZone)
                .build();

        if (staffRequest) {
            if (!banAnService.isTableAvailable(banAn.getId(), availabilityRequest)) {
                return BaseResponse.error(409, SLOT_CONFLICT_MESSAGE);
            }
        } else {
            BaseResponse<List<com.dev.backend.dto.response.BanAnResponse>> availability = banAnService
                    .getAvailableTables(availabilityRequest);
            if (availability.getData() == null || availability.getData().isEmpty()) {
                return BaseResponse.error(409,
                        "Khu vực này hiện không còn bàn phù hợp trong khung giờ đã chọn. Vui lòng chọn khu vực khác.");
            }
        }

        TableReservationStatus status = staffRequest
                ? TableReservationStatus.CONFIRMED
                : TableReservationStatus.PENDING;
        DatBan datBan = DatBan.builder()
                .nguoiDung(resolveNguoiDung(nguoiDungId))
                .banAn(banAn)
                .preferredZone(preferredZone)
                .reservationDate(request.getReservationDate())
                .slotStart(request.getSlotStart())
                .slotEnd(slotEnd)
                .partySize(request.getPartySize())
                .contactName(trimToNull(request.getContactName()))
                .contactPhone(trimToNull(request.getContactPhone()))
                .status(status)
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
            return BaseResponse.error(404, "Không tìm thấy đặt bàn");
        }
        if (datBan.getNguoiDung() != null
                && nguoiDungId != null
                && !datBan.getNguoiDung().getId().equals(nguoiDungId)) {
            return BaseResponse.error(403, "Bạn không có quyền hủy đặt bàn này");
        }
        if (datBan.getStatus() != TableReservationStatus.PENDING) {
            return BaseResponse.error(422, "Chỉ yêu cầu đặt bàn đang chờ xác nhận mới được hủy");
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
    @Transactional(readOnly = true)
    public BaseResponse<Page<DatBanResponse>> getPendingReservations(int page, int size) {
        int safePage = Math.max(page, 0);
        int safeSize = Math.min(Math.max(size, 1), 50);
        Page<DatBanResponse> reservations = datBanRepository.findPendingReservationsPage(
                PageRequest.of(safePage, safeSize))
                .map(this::toResponse);
        return BaseResponse.success(reservations);
    }

    @Override
    @Transactional
    public BaseResponse<DatBanResponse> updateReservationStatus(
            String id,
            TableReservationStatus targetStatus,
            String cancellationReason) {
        if (targetStatus == null) {
            return BaseResponse.error(400, "Trạng thái đích không được để trống");
        }

        DatBan datBan = datBanRepository.findByIdForUpdate(id).orElse(null);
        if (datBan == null) {
            return BaseResponse.error(404, "Không tìm thấy đặt bàn");
        }

        TableReservationStatus currentStatus = datBan.getStatus();
        if (currentStatus == TableReservationStatus.CONFIRMED
                && targetStatus == TableReservationStatus.CANCELLED) {
            return BaseResponse.error(422, "Đặt bàn đã xác nhận không thể hủy");
        }
        if (!ALLOWED_TRANSITIONS.getOrDefault(currentStatus, List.of()).contains(targetStatus)) {
            return BaseResponse.error(422,
                    "Không thể chuyển trạng thái đặt bàn từ " + currentStatus + " sang " + targetStatus);
        }
        if (targetStatus == TableReservationStatus.CANCELLED) {
            String normalizedReason = trimToNull(cancellationReason);
            if (normalizedReason == null) {
                return BaseResponse.error(400, "Lý do hủy đặt bàn không được để trống");
            }
            String updatedNote = appendCancellationReason(datBan.getNote(), normalizedReason);
            if (updatedNote.length() > NOTE_MAX_LENGTH) {
                return BaseResponse.error(400, "Ghi chú và lý do hủy không được vượt quá 300 ký tự");
            }
            datBan.setNote(updatedNote);
        }
        if (targetStatus == TableReservationStatus.NO_SHOW && !isNoShowWindowReached(datBan)) {
            return BaseResponse.error(422, "Chỉ được đánh dấu khách không đến sau "
                    + NO_SHOW_GRACE_MINUTES + " phút kể từ giờ bắt đầu đặt bàn.");
        }
        if (targetStatus == TableReservationStatus.SEATED && !isSeatingWindowAllowed(datBan)) {
            return BaseResponse.error(422, "Chỉ có thể nhận khách trong khoảng 30 phút trước hoặc sau giờ đặt bàn.");
        }

        datBan.setStatus(targetStatus);
        return BaseResponse.success(toResponse(datBanRepository.save(datBan)));
    }

    @Override
    @Transactional
    public BaseResponse<DatBanResponse> confirmReservation(String id, String banAnId) {
        if (banAnId == null || banAnId.isBlank()) {
            return BaseResponse.error(400, "Bàn ăn không được để trống");
        }

        DatBan datBan = datBanRepository.findById(id).orElse(null);
        if (datBan == null) {
            return BaseResponse.error(404, "Không tìm thấy đặt bàn");
        }
        if (datBan.getStatus() != TableReservationStatus.PENDING) {
            return BaseResponse.error(422, "Chỉ đặt bàn PENDING mới được xác nhận");
        }

        BanAn banAn = banAnRepository.findByIdForUpdate(banAnId).orElse(null);
        if (banAn == null || !Boolean.TRUE.equals(banAn.getIsActive())) {
            return BaseResponse.error(404, "Không tìm thấy bàn ăn đang hoạt động");
        }
        if (banAn.getCapacity() < datBan.getPartySize()) {
            return BaseResponse.error(400, "Sức chứa của bàn không đủ cho số khách");
        }

        BanAnAvailabilityRequest availabilityRequest = BanAnAvailabilityRequest.builder()
                .reservationDate(datBan.getReservationDate())
                .slotStart(datBan.getSlotStart())
                .slotEnd(datBan.getSlotEnd())
                .partySize(datBan.getPartySize())
                .build();
        if (!banAnService.isTableAvailable(banAn.getId(), availabilityRequest)) {
            return BaseResponse.error(409, SLOT_CONFLICT_MESSAGE);
        }

        datBan.setBanAn(banAn);
        datBan.setStatus(TableReservationStatus.CONFIRMED);
        DatBan saved = datBanRepository.saveAndFlush(datBan);
        // Đơn do khách tự đặt (PENDING) -> báo khách khi nhà hàng xác nhận.
        // Đơn nhân viên tạo hộ không gửi: nguoi_dung lúc đó là tài khoản nhân viên.
        bookingEmailService.guiEmailDatBanThanhCong(saved);
        return BaseResponse.success(toResponse(saved));
    }

    @Override
    @Transactional
    public BaseResponse<DatBanResponse> changeTable(String id, String banAnId) {
        if (banAnId == null || banAnId.isBlank()) {
            return BaseResponse.error(400, "Bàn mới không được để trống");
        }

        DatBan datBan = datBanRepository.findById(id).orElse(null);
        if (datBan == null) {
            return BaseResponse.error(404, "Không tìm thấy đặt bàn");
        }
        if (datBan.getStatus() != TableReservationStatus.CONFIRMED
                && datBan.getStatus() != TableReservationStatus.SEATED) {
            return BaseResponse.error(422, "Chỉ đặt bàn CONFIRMED hoặc SEATED mới được đổi bàn");
        }
        if (datBan.getBanAn() != null && banAnId.equals(datBan.getBanAn().getId())) {
            return BaseResponse.success(toResponse(datBan));
        }

        BanAn newTable = banAnRepository.findById(banAnId).orElse(null);
        if (newTable == null || !Boolean.TRUE.equals(newTable.getIsActive())) {
            return BaseResponse.error(404, "Không tìm thấy bàn mới đang hoạt động");
        }
        if (newTable.getCapacity() < datBan.getPartySize()) {
            return BaseResponse.error(400, "Sức chứa của bàn mới không đủ cho số khách");
        }

        BanAnAvailabilityRequest availabilityRequest = BanAnAvailabilityRequest.builder()
                .reservationDate(datBan.getReservationDate())
                .slotStart(datBan.getSlotStart())
                .slotEnd(datBan.getSlotEnd())
                .partySize(datBan.getPartySize())
                .build();
        if (!banAnService.isTableAvailable(newTable.getId(), availabilityRequest)) {
            return BaseResponse.error(409, "Bàn mới không khả dụng trong khung giờ của đặt bàn.");
        }

        datBan.setBanAn(newTable);
        return BaseResponse.success(toResponse(datBanRepository.saveAndFlush(datBan)));
    }

    private BaseResponse<DatBanResponse> validateRequest(DatBanRequest request, boolean staffRequest) {
        if (request == null) {
            return BaseResponse.error(400, "Thông tin đặt bàn không được để trống");
        }
        if (staffRequest && (request.getBanAnId() == null || request.getBanAnId().isBlank())) {
            return BaseResponse.error(400, "Bàn ăn không được để trống");
        }
        if (!staffRequest && request.getBanAnId() != null && !request.getBanAnId().isBlank()) {
            return BaseResponse.error(400, "Khách đặt bàn không được tự chọn bàn ăn");
        }
        if (!staffRequest && trimToNull(request.getPreferredZone()) == null) {
            return BaseResponse.error(400, "Khu vực mong muốn không được để trống");
        }
        if (request.getReservationDate() == null) {
            return BaseResponse.error(400, "Ngày đặt bàn không được để trống");
        }
        if (request.getSlotStart() == null) {
            return BaseResponse.error(400, "Thời gian bắt đầu không được để trống");
        }
        LocalDateTime requestedStart = LocalDateTime.of(request.getReservationDate(), request.getSlotStart());
        LocalDateTime currentTime = LocalDateTime.now();
        boolean validStart = staffRequest
                ? requestedStart.plusMinutes(1).isAfter(currentTime)
                : requestedStart.isAfter(currentTime);
        if (!validStart) {
            return BaseResponse.error(400, "Thời gian bắt đầu phải lớn hơn thời gian hiện tại.");
        }
        if (request.getPartySize() == null || request.getPartySize() <= 0) {
            return BaseResponse.error(400, "Số lượng khách phải lớn hơn 0");
        }
        if (request.getContactName() == null || request.getContactName().isBlank()) {
            return BaseResponse.error(400, "Tên liên hệ không được để trống");
        }
        String phone = trimToNull(request.getContactPhone());
        if (!staffRequest && phone == null) {
            return BaseResponse.error(400, "Số điện thoại không được để trống");
        }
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

    private boolean isSeatingWindowAllowed(DatBan datBan) {
        LocalDateTime start = LocalDateTime.of(datBan.getReservationDate(), datBan.getSlotStart());
        LocalDateTime now = LocalDateTime.now();
        return !now.isBefore(start.minusMinutes(NO_SHOW_GRACE_MINUTES))
                && !now.isAfter(start.plusMinutes(NO_SHOW_GRACE_MINUTES));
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
                .banAnId(banAn != null ? banAn.getId() : null)
                .preferredZone(datBan.getPreferredZone())
                .tableNumber(banAn != null ? banAn.getTableNumber() : null)
                .capacity(banAn != null ? banAn.getCapacity() : null)
                .zone(banAn != null ? banAn.getZone() : null)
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

    private String appendCancellationReason(String note, String cancellationReason) {
        String reasonNote = CANCELLATION_NOTE_PREFIX + cancellationReason;
        String normalizedNote = trimToNull(note);
        return normalizedNote == null ? reasonNote : normalizedNote + System.lineSeparator() + reasonNote;
    }
}
