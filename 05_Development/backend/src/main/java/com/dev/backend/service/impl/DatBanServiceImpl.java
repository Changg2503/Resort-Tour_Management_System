package com.dev.backend.service.impl;

import com.dev.backend.constant.enums.TableReservationStatus;
import com.dev.backend.dto.request.DatBanRequest;
import com.dev.backend.dto.response.BaseResponse;
import com.dev.backend.dto.response.DatBanResponse;
import com.dev.backend.dto.response.MyDiningReservationResponse;
import com.dev.backend.entity.BanAn;
import com.dev.backend.entity.DatBan;
import com.dev.backend.entity.NguoiDung;
import com.dev.backend.repository.BanAnRepository;
import com.dev.backend.repository.DatBanRepository;
import com.dev.backend.repository.NguoiDungRepository;
import com.dev.backend.service.BookingEmailService;
import com.dev.backend.service.DatBanService;
import com.dev.backend.service.HoaDonPhienBanService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class DatBanServiceImpl implements DatBanService {

    private static final int NO_SHOW_GRACE_MINUTES = 30;
    private static final int DEFAULT_RESERVATION_HOURS = 2;
    private static final int NOTE_MAX_LENGTH = 300;
    private static final String CANCELLATION_NOTE_PREFIX = "Lý do hủy: ";
    private static final String NO_AVAILABLE_TABLE_MESSAGE = "Không còn bàn đang hoạt động, đủ sức chứa và phù hợp trong khung giờ đã chọn.";
    private static final List<TableReservationStatus> OCCUPYING_STATUSES = List.of(
            TableReservationStatus.CONFIRMED,
            TableReservationStatus.SEATED);

    private static final Map<TableReservationStatus, List<TableReservationStatus>> ALLOWED_TRANSITIONS = new EnumMap<>(
            TableReservationStatus.class);

    static {
        ALLOWED_TRANSITIONS.put(TableReservationStatus.CONFIRMED,
                List.of(TableReservationStatus.SEATED,
                        TableReservationStatus.CANCELLED,
                        TableReservationStatus.NO_SHOW));
        ALLOWED_TRANSITIONS.put(TableReservationStatus.SEATED, List.of(TableReservationStatus.COMPLETED));
        ALLOWED_TRANSITIONS.put(TableReservationStatus.COMPLETED, List.of());
        ALLOWED_TRANSITIONS.put(TableReservationStatus.CANCELLED, List.of());
        ALLOWED_TRANSITIONS.put(TableReservationStatus.NO_SHOW, List.of());
    }

    private final DatBanRepository datBanRepository;
    private final BanAnRepository banAnRepository;
    private final NguoiDungRepository nguoiDungRepository;
    private final BookingEmailService bookingEmailService;
    private final HoaDonPhienBanService hoaDonPhienBanService;

    @Override
    @Transactional
    public BaseResponse<DatBanResponse> createReservation(DatBanRequest request, String nguoiDungId) {
        return createReservation(request, nguoiDungId, false);
    }

    // @trace UC12 | BR-BIZ-26
    /**
     * Tự động chọn bàn theo sức chứa nhỏ nhất phù hợp. Khóa các bàn ứng viên theo
     * cùng một thứ tự
     * trước khi kiểm tra overlap để hai request đồng thời không thể cùng gán một
     * bàn.
     */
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
        LocalTime slotEnd = calculateSlotEnd(request.getSlotStart());
        List<BanAn> candidates = banAnRepository.findAllocationCandidatesForUpdate(
                request.getPartySize(),
                preferredZone);
        if (candidates.isEmpty()) {
            return BaseResponse.error(409, NO_AVAILABLE_TABLE_MESSAGE);
        }

        Set<String> occupiedIds = new HashSet<>(datBanRepository.findOccupiedTableIds(
                request.getReservationDate(),
                request.getSlotStart(),
                slotEnd,
                OCCUPYING_STATUSES));
        BanAn assignedTable = candidates.stream()
                .filter(candidate -> !occupiedIds.contains(candidate.getId()))
                .findFirst()
                .orElse(null);
        if (assignedTable == null) {
            return BaseResponse.error(409, NO_AVAILABLE_TABLE_MESSAGE);
        }

        DatBan datBan = DatBan.builder()
                // [UC12] Tài khoản nhân viên chỉ tạo hộ, không phải chủ đơn hay email dự phòng của khách.
                .nguoiDung(staffRequest ? null : resolveNguoiDung(nguoiDungId))
                .banAn(assignedTable)
                .preferredZone(preferredZone)
                .reservationDate(request.getReservationDate())
                .slotStart(request.getSlotStart())
                .slotEnd(slotEnd)
                .partySize(request.getPartySize())
                .contactName(trimToNull(request.getContactName()))
                .contactPhone(trimToNull(request.getContactPhone()))
                .contactEmail(normalizeEmail(request.getContactEmail()))
                .status(TableReservationStatus.CONFIRMED)
                .note(trimToNull(request.getNote()))
                .build();

        DatBan saved = datBanRepository.saveAndFlush(datBan);
        bookingEmailService.guiEmailDatBanThanhCong(saved);
        return BaseResponse.<DatBanResponse>builder()
                .code(201)
                .msg("Đặt bàn thành công và đã được xác nhận")
                .data(toResponse(saved))
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public BaseResponse<Page<DatBanResponse>> getStaffReservations(
            LocalDate startDate,
            LocalDate endDate,
            TableReservationStatus status,
            String keyword,
            Pageable pageable) {
        if (startDate != null && endDate != null && startDate.isAfter(endDate)) {
            return BaseResponse.error(400, "Ngày bắt đầu không được sau ngày kết thúc.");
        }
        Page<DatBanResponse> reservations = datBanRepository.findStaffReservationsPage(
                startDate,
                endDate,
                status,
                trimToNull(keyword),
                pageable)
                .map(this::toResponse);
        return BaseResponse.success(reservations);
    }

    /**
     * @trace UC12 - Không suy diễn đơn khách vãng lai từ email hoặc số điện thoại.
     */
    @Override
    @Transactional(readOnly = true)
    public BaseResponse<Page<MyDiningReservationResponse>> getMyReservations(String nguoiDungId, Pageable pageable) {
        if (nguoiDungId == null || nguoiDungId.isBlank()) {
            return BaseResponse.error(401, "Bạn chưa đăng nhập hoặc phiên đã hết hạn");
        }
        Page<MyDiningReservationResponse> reservations = datBanRepository
                .findByNguoiDung_IdOrderByReservationDateDescSlotStartDescCreatedAtDesc(nguoiDungId, pageable)
                .map(this::toMyReservationResponse);
        return BaseResponse.success(reservations);
    }

    // @trace UC12 | BR-BIZ-26
    /**
     * Các endpoint gọi method này đều được giới hạn cho nhân viên tại Controller.
     */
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
        if (!ALLOWED_TRANSITIONS.getOrDefault(currentStatus, List.of()).contains(targetStatus)) {
            return BaseResponse.error(422, "Không thể chuyển trạng thái đặt bàn theo thao tác đã chọn.");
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
        if (targetStatus == TableReservationStatus.SEATED) {
            if (!isSeatingAllowedAt(datBan, LocalDateTime.now())) {
                return BaseResponse.error(422, "Chỉ có thể nhận khách sớm tối đa 30 phút trước giờ đặt bàn.");
            }
            BanAn reservationTable = datBan.getBanAn();
            if (reservationTable == null || reservationTable.getId() == null) {
                return BaseResponse.error(422, "Đặt bàn chưa được gán bàn phục vụ hợp lệ.");
            }
            BanAn lockedTable = banAnRepository.findByIdForUpdate(reservationTable.getId()).orElse(null);
            if (lockedTable == null || !Boolean.TRUE.equals(lockedTable.getIsActive())) {
                return BaseResponse.error(409, "Bàn phục vụ không còn hoạt động.");
            }
            if (datBanRepository.existsByBanAn_IdAndStatusAndIdNot(
                    lockedTable.getId(), TableReservationStatus.SEATED, datBan.getId())) {
                return BaseResponse.error(409, "Bàn đang được phục vụ cho một lượt khách khác.");
            }
        }
        if (targetStatus == TableReservationStatus.COMPLETED
                && !hoaDonPhienBanService.canCompleteSession(datBan)) {
            return BaseResponse.error(422, "Vui lòng hoàn tất thanh toán trước khi hoàn thành bàn.");
        }

        datBan.setStatus(targetStatus);
        return BaseResponse.success(toResponse(datBanRepository.save(datBan)));
    }

    // @trace UC12 | BR-BIZ-26
    /**
     * Khóa bàn đích trước khi kiểm tra overlap; cùng cơ chế khóa với luồng tự động
     * gán bàn.
     */
    @Override
    @Transactional
    public BaseResponse<DatBanResponse> changeTable(String id, String banAnId) {
        if (banAnId == null || banAnId.isBlank()) {
            return BaseResponse.error(400, "Bàn mới không được để trống");
        }

        DatBan datBan = datBanRepository.findByIdForUpdate(id).orElse(null);
        if (datBan == null) {
            return BaseResponse.error(404, "Không tìm thấy đặt bàn");
        }
        if (datBan.getStatus() != TableReservationStatus.CONFIRMED
                && datBan.getStatus() != TableReservationStatus.SEATED) {
            return BaseResponse.error(422, "Chỉ có thể đổi bàn cho lượt đặt bàn đã xác nhận hoặc đang phục vụ.");
        }
        if (banAnId.equals(datBan.getBanAn().getId())) {
            return BaseResponse.success(toResponse(datBan));
        }

        BanAn newTable = banAnRepository.findByIdForUpdate(banAnId).orElse(null);
        if (newTable == null || !Boolean.TRUE.equals(newTable.getIsActive())) {
            return BaseResponse.error(404, "Không tìm thấy bàn mới đang hoạt động");
        }
        if (newTable.getCapacity() < datBan.getPartySize()) {
            return BaseResponse.error(400, "Sức chứa của bàn mới không đủ cho số khách");
        }

        List<String> occupiedIds = datBanRepository.findOccupiedTableIds(
                datBan.getReservationDate(),
                datBan.getSlotStart(),
                datBan.getSlotEnd(),
                OCCUPYING_STATUSES);
        if (occupiedIds.contains(newTable.getId())) {
            return BaseResponse.error(409, "Bàn mới không khả dụng trong khung giờ của đặt bàn.");
        }

        datBan.setBanAn(newTable);
        return BaseResponse.success(toResponse(datBanRepository.saveAndFlush(datBan)));
    }

    private BaseResponse<DatBanResponse> validateRequest(DatBanRequest request, boolean staffRequest) {
        if (request == null) {
            return BaseResponse.error(400, "Thông tin đặt bàn không được để trống");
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
        if (trimToNull(request.getContactName()) == null) {
            return BaseResponse.error(400, "Tên liên hệ không được để trống");
        }
        String phone = trimToNull(request.getContactPhone());
        if (!staffRequest && phone == null) {
            return BaseResponse.error(400, "Số điện thoại không được để trống");
        }
        if (phone != null && !phone.matches("^\\d{10,11}$")) {
            return BaseResponse.error(400, "Số điện thoại không hợp lệ.");
        }
        String email = trimToNull(request.getContactEmail());
        if (email != null && (email.length() > 190 || !email.matches("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$"))) {
            return BaseResponse.error(400, "Email liên hệ không hợp lệ");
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

    static boolean isSeatingAllowedAt(DatBan datBan, LocalDateTime currentTime) {
        if (datBan.getReservationDate() == null || datBan.getSlotStart() == null
                || datBan.getSlotEnd() == null || currentTime == null) {
            return false;
        }
        LocalDateTime start = LocalDateTime.of(datBan.getReservationDate(), datBan.getSlotStart());
        LocalDateTime end = LocalDateTime.of(datBan.getReservationDate(), datBan.getSlotEnd());
        if (!datBan.getSlotEnd().isAfter(datBan.getSlotStart()))
            end = end.plusDays(1);
        return !currentTime.isBefore(start.minusMinutes(NO_SHOW_GRACE_MINUTES)) && currentTime.isBefore(end);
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
                .preferredZone(datBan.getPreferredZone())
                .tableNumber(banAn.getTableNumber())
                .capacity(banAn.getCapacity())
                .zone(banAn.getZone())
                .reservationDate(datBan.getReservationDate())
                .slotStart(datBan.getSlotStart())
                .slotEnd(datBan.getSlotEnd())
                .partySize(datBan.getPartySize())
                .contactName(datBan.getContactName())
                .contactPhone(datBan.getContactPhone())
                .contactEmail(datBan.getContactEmail())
                .status(datBan.getStatus())
                .note(datBan.getNote())
                .createdAt(datBan.getCreatedAt())
                .activeSlot(datBan.getActiveSlot())
                .build();
    }

    private MyDiningReservationResponse toMyReservationResponse(DatBan datBan) {
        BanAn banAn = datBan.getBanAn();
        return MyDiningReservationResponse.builder()
                .tableNumber(banAn != null ? banAn.getTableNumber() : null)
                .zone(banAn != null ? banAn.getZone() : datBan.getPreferredZone())
                .reservationDate(datBan.getReservationDate())
                .slotStart(datBan.getSlotStart())
                .slotEnd(datBan.getSlotEnd())
                .partySize(datBan.getPartySize())
                .contactName(datBan.getContactName())
                .contactPhone(datBan.getContactPhone())
                .contactEmail(datBan.getContactEmail())
                .status(datBan.getStatus())
                .note(datBan.getNote())
                .createdAt(datBan.getCreatedAt())
                .build();
    }

    private String normalizeEmail(String value) {
        String email = trimToNull(value);
        return email != null ? email.toLowerCase(Locale.ROOT) : null;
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
