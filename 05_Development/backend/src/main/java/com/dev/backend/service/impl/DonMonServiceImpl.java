package com.dev.backend.service.impl;

import com.dev.backend.constant.enums.BookingStatus;
import com.dev.backend.constant.enums.Direction;
import com.dev.backend.constant.enums.OpenClosedStatus;
import com.dev.backend.constant.enums.OrderStatus;
import com.dev.backend.constant.enums.OrderType;
import com.dev.backend.constant.enums.SourceRefType;
import com.dev.backend.constant.enums.TableReservationStatus;
import com.dev.backend.constant.enums.TransactionType;
import com.dev.backend.dto.request.DonMonItemRequest;
import com.dev.backend.dto.request.DonMonRequest;
import com.dev.backend.dto.response.BaseResponse;
import com.dev.backend.dto.response.DonMonItemResponse;
import com.dev.backend.dto.response.DonMonResponse;
import com.dev.backend.dto.response.MyDiningOrderItemResponse;
import com.dev.backend.dto.response.MyDiningOrderResponse;
import com.dev.backend.dto.response.RoomServiceStayResponse;
import com.dev.backend.entity.BanAn;
import com.dev.backend.entity.ChiTietDonMon;
import com.dev.backend.entity.DatPhong;
import com.dev.backend.entity.DatBan;
import com.dev.backend.entity.DonMon;
import com.dev.backend.entity.LichSuTrangThaiDon;
import com.dev.backend.entity.MonAn;
import com.dev.backend.entity.NguoiDung;
import com.dev.backend.entity.SoKhach;
import com.dev.backend.repository.BanAnRepository;
import com.dev.backend.repository.DatPhongRepository;
import com.dev.backend.repository.DatBanRepository;
import com.dev.backend.repository.DonMonRepository;
import com.dev.backend.repository.GiaoDichSoKhachRepository;
import com.dev.backend.repository.MonAnRepository;
import com.dev.backend.repository.NguoiDungRepository;
import com.dev.backend.repository.SoKhachRepository;
import com.dev.backend.service.DonMonService;
import com.dev.backend.service.KotRealtimeService;
import com.dev.backend.service.HoaDonPhienBanService;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class DonMonServiceImpl implements DonMonService {

    private static final ZoneId VIETNAM_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
    private static final DateTimeFormatter ORDER_CODE_DATE = DateTimeFormatter.ofPattern("yyMMdd");
    private static final String ORDER_CODE_PREFIX = "KOT";
    private static final int ORDER_CODE_LOCK_TIMEOUT_SECONDS = 5;
    private static final int DEFAULT_KITCHEN_PAGE_SIZE = 9;
    private static final int MAX_KITCHEN_PAGE_SIZE = 100;
    private static final int ORDER_NOTE_MAX_LENGTH = 300;
    private static final String ROOM_SERVICE_DELIVERY_PREFIX = "Giao phòng ";
    private static final String LEGACY_ROOM_SERVICE_DELIVERY_PREFIX = "Room Service - Giao phòng ";
    private static final String CANCELLATION_NOTE_PREFIX = "Lý do hủy: ";
    private static final Map<OrderStatus, List<OrderStatus>> ALLOWED_TRANSITIONS = new EnumMap<>(OrderStatus.class);

    static {
        ALLOWED_TRANSITIONS.put(OrderStatus.PENDING, List.of(OrderStatus.PREPARING, OrderStatus.CANCELLED));
        ALLOWED_TRANSITIONS.put(OrderStatus.PREPARING, List.of(OrderStatus.SERVED));
        ALLOWED_TRANSITIONS.put(OrderStatus.SERVED, List.of());
        ALLOWED_TRANSITIONS.put(OrderStatus.CANCELLED, List.of());
    }

    private final DonMonRepository donMonRepository;
    private final MonAnRepository monAnRepository;
    private final DatPhongRepository datPhongRepository;
    private final DatBanRepository datBanRepository;
    private final BanAnRepository banAnRepository;
    private final NguoiDungRepository nguoiDungRepository;
    private final SoKhachRepository soKhachRepository;
    private final GiaoDichSoKhachRepository giaoDichSoKhachRepository;
    private final KotRealtimeService kotRealtimeService;
    private final HoaDonPhienBanService hoaDonPhienBanService;

    @PersistenceContext
    private EntityManager entityManager;

    @Override
    @Transactional
    public BaseResponse<DonMonResponse> placeOrder(DonMonRequest request, String nguoiDungId, boolean staffOrder) {
        BaseResponse<DonMonResponse> invalid = validateBaseRequest(request);
        if (invalid != null) {
            return invalid;
        }

        DatPhongRepository.Module3BookingInfo bookingInfo = null;
        DatPhongRepository.RoomServiceStayInfo roomServiceStay = null;
        DatPhong datPhong = null;
        BanAn banAn = null;
        DatBan datBan = null;
        String deliveryRoomNumber = null;

        if (request.getOrderType() == OrderType.ROOM_SERVICE) {
            // [UC11] Nhân viên phải chọn phòng thực tế; không tin datPhongId do client tự
            // gửi.
            if (staffOrder) {
                if (request.getRoomId() == null || request.getRoomId().isBlank()) {
                    return BaseResponse.error(400, "Vui lòng chọn phòng đang lưu trú để tạo dịch vụ tại phòng.");
                }
                roomServiceStay = datPhongRepository
                        .findModule3RoomServiceStayByRoomId(request.getRoomId().trim(), BookingStatus.CHECKED_IN.name())
                        .orElse(null);
                if (roomServiceStay == null) {
                    return BaseResponse.error(400, "Phòng đã chọn không có lượt lưu trú hợp lệ đang lưu trú.");
                }
                bookingInfo = datPhongRepository.findModule3BookingInfoById(roomServiceStay.getDatPhongId()).orElse(null);
                deliveryRoomNumber = roomServiceStay.getRoomNumber();
            } else {
                bookingInfo = resolveCheckedInBooking(request, nguoiDungId);
            }
            if (bookingInfo == null) {
                return BaseResponse.error(400, staffOrder
                        ? "Không tìm thấy lượt lưu trú hợp lệ của phòng đã chọn."
                        : "Dịch vụ tại phòng chỉ áp dụng cho lượt lưu trú hiện tại của tài khoản.");
            }
            datPhong = entityManager.getReference(DatPhong.class, bookingInfo.getId());
        }

        if (request.getOrderType() == OrderType.DINE_IN) {
            if (request.getBanAnId() == null || request.getBanAnId().isBlank()) {
                return BaseResponse.error(400, "Đơn dùng tại nhà hàng phải chọn bàn ăn.");
            }
            if (request.getDatBanId() == null || request.getDatBanId().isBlank()) {
                return BaseResponse.error(400, "Đơn dùng tại nhà hàng phải gắn với phiên đặt bàn đang phục vụ.");
            }
            datBan = datBanRepository.findByIdForUpdate(request.getDatBanId()).orElse(null);
            if (datBan == null) {
                return BaseResponse.error(404, "Không tìm thấy phiên đặt bàn.");
            }
            if (datBan.getStatus() != TableReservationStatus.SEATED) {
                return BaseResponse.error(409, "Phiên đặt bàn chưa sẵn sàng phục vụ.");
            }
            if (hoaDonPhienBanService.isSessionSettled(datBan)) {
                return BaseResponse.error(409, "Phiên bàn đã thanh toán, không thể gọi thêm món.");
            }
            if (datBan.getBanAn() == null || !request.getBanAnId().equals(datBan.getBanAn().getId())) {
                return BaseResponse.error(409, "Bàn ăn không thuộc phiên đặt bàn đang phục vụ.");
            }
            if (!Boolean.TRUE.equals(datBan.getBanAn().getIsActive())) {
                return BaseResponse.error(409, "Bàn ăn hiện không khả dụng.");
            }
            banAn = banAnRepository.findByIdForUpdate(request.getBanAnId()).orElse(null);
            if (banAn == null || !Boolean.TRUE.equals(banAn.getIsActive())) {
                return BaseResponse.error(404, "Không tìm thấy bàn ăn đang hoạt động.");
            }
            if (!isReservationServingNow(datBan)) {
                return BaseResponse.error(409, staffOrder
                        ? "Bàn chưa có lượt đặt bàn đang sử dụng. Vui lòng tạo đặt bàn hoặc xếp khách vào bàn trước khi tạo đơn tại bàn."
                        : "Bàn chưa sẵn sàng phục vụ. Vui lòng đặt bàn hoặc liên hệ nhân viên nhà hàng.");
            }
        }

        List<ChiTietDonMon> details = new ArrayList<>();
        BigDecimal totalAmount = BigDecimal.ZERO;

        for (DonMonItemRequest itemRequest : request.getItems()) {
            BaseResponse<DonMonResponse> itemInvalid = validateItemRequest(itemRequest);
            if (itemInvalid != null) {
                return itemInvalid;
            }

            MonAn monAn = monAnRepository.findById(itemRequest.getMonAnId()).orElse(null);
            if (monAn == null) {
                return BaseResponse.error(404, "Không tìm thấy món ăn đã chọn.");
            }
            if (!Boolean.TRUE.equals(monAn.getIsAvailable())
                    || monAn.getNhomMonAn() == null
                    || !Boolean.TRUE.equals(monAn.getNhomMonAn().getIsActive())) {
                return BaseResponse.error(400, "Món ăn đã chọn hiện không khả dụng.");
            }

            BigDecimal lineTotal = monAn.getPrice().multiply(BigDecimal.valueOf(itemRequest.getQuantity()));
            totalAmount = totalAmount.add(lineTotal);

            details.add(ChiTietDonMon.builder()
                    .monAn(monAn)
                    .quantity(itemRequest.getQuantity())
                    .unitPrice(monAn.getPrice())
                    .note(trimToNull(itemRequest.getNote()))
                    .build());
        }

        String orderNote = request.getOrderType() == OrderType.ROOM_SERVICE && deliveryRoomNumber != null
                ? buildRoomServiceNote(deliveryRoomNumber, request.getNote())
                : trimToNull(request.getNote());
        if (orderNote != null && orderNote.length() > ORDER_NOTE_MAX_LENGTH) {
            return BaseResponse.error(400,
                    "Ghi chú đơn dịch vụ tại phòng vượt quá 300 ký tự sau khi thêm thông tin phòng giao.");
        }

        DonMon donMon = DonMon.builder()
                .orderCode(generateOrderCode())
                .orderType(request.getOrderType())
                .datPhong(datPhong)
                .banAn(banAn)
                .datBan(datBan)
                .nguoiDung(resolveNguoiDung(nguoiDungId))
                .status(OrderStatus.PENDING)
                .chargeToRoom(Boolean.TRUE.equals(request.getChargeToRoom()) && datPhong != null)
                .totalAmount(totalAmount)
                .note(orderNote)
                .items(details)
                .build();

        details.forEach(detail -> detail.setDonMon(donMon));
        DonMon saved = donMonRepository.save(donMon);
        DonMonResponse response = toResponse(saved, bookingInfo, roomServiceStay);
        kotRealtimeService.publishOrderCreated(response);
        return BaseResponse.<DonMonResponse>builder()
                .code(201)
                .msg("Đặt món thành công.")
                .data(response)
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public BaseResponse<Page<DonMonResponse>> getKitchenOrders(
            OrderStatus status,
            OrderType orderType,
            String keyword,
            LocalDate orderedDate,
            int page,
            int size) {
        int safePage = Math.max(page, 0);
        int safeSize = safePageSize(size);
        Pageable pageable = PageRequest.of(safePage, safeSize);
        LocalDateTime orderedStart = orderedDate == null ? null : orderedDate.atStartOfDay();
        LocalDateTime orderedEnd = orderedDate == null ? null : orderedDate.plusDays(1).atStartOfDay();
        Page<DonMon> pageResult = donMonRepository.findKitchenOrdersPage(
                status, orderType, trimToNull(keyword), orderedStart, orderedEnd, pageable);
        List<String> ids = pageResult.getContent().stream().map(DonMon::getId).toList();

        List<DonMonResponse> responses;
        if (ids.isEmpty()) {
            responses = List.of();
        } else {
            Map<String, DonMon> ordersById = donMonRepository.findKitchenOrdersWithDetails(ids).stream()
                    .collect(Collectors.toMap(DonMon::getId, Function.identity(), (first, second) -> first));
            responses = ids.stream()
                    .map(ordersById::get)
                    .filter(Objects::nonNull)
                    .map(this::toResponse)
                    .toList();
        }

        return BaseResponse.success(new PageImpl<>(responses, pageable, pageResult.getTotalElements()));
    }

    @Override
    @Transactional(readOnly = true)
    public BaseResponse<Page<DonMonResponse>> getBillingOrders(
            OrderType orderType,
            Boolean folioCharged,
            String keyword,
            int page,
            int size) {
        int safePage = Math.max(page, 0);
        int safeSize = safePageSize(size);
        Pageable pageable = PageRequest.of(safePage, safeSize);
        Page<DonMon> pageResult = donMonRepository.findBillingOrdersPage(orderType, folioCharged, trimToNull(keyword),
                pageable);
        List<String> ids = pageResult.getContent().stream().map(DonMon::getId).toList();

        List<DonMonResponse> responses;
        if (ids.isEmpty()) {
            responses = List.of();
        } else {
            Map<String, DonMon> ordersById = donMonRepository.findKitchenOrdersWithDetails(ids).stream()
                    .collect(Collectors.toMap(DonMon::getId, Function.identity(), (first, second) -> first));
            responses = ids.stream()
                    .map(ordersById::get)
                    .filter(Objects::nonNull)
                    .map(this::toResponse)
                    .toList();
        }

        return BaseResponse.success(new PageImpl<>(responses, pageable, pageResult.getTotalElements()));
    }

    /**
     * @trace UC11 - Danh sách phòng thực tế đang lưu trú cho nhân viên tạo Room
     *        Service.
     */
    @Override
    @Transactional(readOnly = true)
    public BaseResponse<List<RoomServiceStayResponse>> getRoomServiceStays() {
        List<RoomServiceStayResponse> stays = datPhongRepository
                .findModule3RoomServiceStays(BookingStatus.CHECKED_IN.name())
                .stream()
                .map(stay -> RoomServiceStayResponse.builder()
                        .roomId(stay.getRoomId())
                        .roomNumber(stay.getRoomNumber())
                        .bookingCode(stay.getBookingCode())
                        .contactName(stay.getContactName())
                        .contactPhoneMasked(maskPhone(stay.getContactPhone()))
                        .checkOutDate(stay.getCheckOutDate())
                        .build())
                .toList();
        return BaseResponse.success(stays);
    }

    /**
     * @trace UC11 - Lịch sử KOT chỉ gồm đơn liên kết trực tiếp với tài khoản hiện
     *        tại.
     */
    @Override
    @Transactional(readOnly = true)
    public BaseResponse<Page<MyDiningOrderResponse>> getMyDiningOrders(String nguoiDungId, int page, int size) {
        if (nguoiDungId == null || nguoiDungId.isBlank()) {
            return BaseResponse.error(401, "Bạn chưa đăng nhập hoặc phiên đã hết hạn");
        }
        Pageable pageable = PageRequest.of(Math.max(page, 0), safePageSize(size));
        Page<DonMon> orders = donMonRepository.findMyDiningOrdersPage(nguoiDungId, pageable);
        List<String> ids = orders.getContent().stream().map(DonMon::getId).toList();
        if (ids.isEmpty()) {
            return BaseResponse.success(new PageImpl<>(List.of(), pageable, orders.getTotalElements()));
        }
        Map<String, DonMon> ordersById = donMonRepository.findMyDiningOrdersWithDetails(ids).stream()
                .collect(Collectors.toMap(DonMon::getId, Function.identity(), (first, second) -> first));
        List<MyDiningOrderResponse> responses = ids.stream()
                .map(ordersById::get)
                .filter(Objects::nonNull)
                .map(this::toMyDiningOrderResponse)
                .toList();
        return BaseResponse.success(new PageImpl<>(responses, pageable, orders.getTotalElements()));
    }

    private int safePageSize(int size) {
        if (size <= 0) {
            return DEFAULT_KITCHEN_PAGE_SIZE;
        }
        return Math.min(size, MAX_KITCHEN_PAGE_SIZE);
    }

    @Override
    @Transactional
    public BaseResponse<DonMonResponse> updateStatus(
            String id,
            OrderStatus targetStatus,
            String cancellationReason,
            String nguoiDungId) {
        if (targetStatus == null) {
            return BaseResponse.error(400, "Trạng thái cần cập nhật không được để trống.");
        }

        DonMon donMon = donMonRepository.findById(id).orElse(null);
        if (donMon == null) {
            return BaseResponse.error(404, "Không tìm thấy đơn món.");
        }

        OrderStatus currentStatus = donMon.getStatus();
        if (!ALLOWED_TRANSITIONS.getOrDefault(currentStatus, List.of()).contains(targetStatus)) {
            return BaseResponse.error(422, "Không thể chuyển trạng thái đơn món theo thao tác đã chọn.");
        }

        if (targetStatus == OrderStatus.CANCELLED) {
            String normalizedReason = trimToNull(cancellationReason);
            if (normalizedReason == null) {
                return BaseResponse.error(400, "Vui lòng nhập lý do hủy đơn món.");
            }
            String noteWithCancellationReason = appendCancellationReason(donMon.getNote(), normalizedReason);
            if (noteWithCancellationReason.length() > ORDER_NOTE_MAX_LENGTH) {
                return BaseResponse.error(400, "Ghi chú đơn món không đủ chỗ để lưu lý do hủy.");
            }
            donMon.setNote(noteWithCancellationReason);
        }

        NguoiDung actor = resolveNguoiDung(nguoiDungId);
        donMon.setStatus(targetStatus);
        donMon.setHandledBy(actor);
        if (targetStatus == OrderStatus.SERVED) {
            donMon.setServedAt(LocalDateTime.now());
        }
        donMon.getStatusHistory().add(LichSuTrangThaiDon.builder()
                .donMon(donMon)
                .fromStatus(currentStatus.name())
                .toStatus(targetStatus.name())
                .changedBy(actor)
                .build());

        DonMonResponse response = toResponse(donMonRepository.save(donMon));
        kotRealtimeService.publishOrderUpdated(response);
        return BaseResponse.success(response);
    }

    @Override
    @Transactional
    public BaseResponse<DonMonResponse> chargeToRoom(String id, String nguoiDungId) {
        DonMon donMon = donMonRepository.findById(id).orElse(null);
        if (donMon == null) {
            return BaseResponse.error(404, "Không tìm thấy đơn món.");
        }
        if (donMon.getOrderType() != OrderType.ROOM_SERVICE) {
            return BaseResponse.error(400, "Chỉ có thể ghi phí dịch vụ tại phòng vào hóa đơn phòng.");
        }
        if (donMon.getStatus() != OrderStatus.SERVED) {
            return BaseResponse.error(400, "Chỉ có thể ghi phí vào hóa đơn phòng sau khi đơn đã được phục vụ.");
        }
        if (!Boolean.TRUE.equals(donMon.getChargeToRoom()) || donMon.getDatPhong() == null) {
            return BaseResponse.error(400, "Đơn món không liên kết với lượt lưu trú để ghi phí.");
        }
        String datPhongId = resolveDatPhongId(donMon);
        DatPhongRepository.Module3BookingInfo bookingInfo = datPhongRepository.findModule3BookingInfoById(datPhongId)
                .orElse(null);
        if (bookingInfo == null || !BookingStatus.CHECKED_IN.name().equals(bookingInfo.getStatus())) {
            return BaseResponse.error(400, "Khách hiện không có lượt lưu trú hợp lệ để ghi phí.");
        }
        if (giaoDichSoKhachRepository.existsBySourceRefTypeAndSourceRefId(SourceRefType.FOOD_ORDER, donMon.getId())) {
            return BaseResponse.error(400, "Đơn món này đã được ghi phí vào hóa đơn phòng trước đó.");
        }

        SoKhach soKhach = soKhachRepository
                .findByDatPhong_IdAndStatus(datPhongId, OpenClosedStatus.OPEN)
                .orElse(null);
        if (soKhach == null) {
            return BaseResponse.error(400, "Không tìm thấy hóa đơn lưu trú đang mở của khách.");
        }

        giaoDichSoKhachRepository.insertFolioTransaction(
                soKhach.getId(),
                TransactionType.FNB.name(),
                Direction.DEBIT.name(),
                donMon.getTotalAmount(),
                "Dịch vụ ăn uống tại phòng (Room Service) - đơn " + donMon.getOrderCode(),
                SourceRefType.FOOD_ORDER.name(),
                donMon.getId(),
                LocalDate.now(),
                trimToNull(nguoiDungId));

        return BaseResponse.success(toResponse(donMon, bookingInfo, resolveRoomServiceStay(donMon, datPhongId)));
    }

    private BaseResponse<DonMonResponse> validateBaseRequest(DonMonRequest request) {
        if (request == null) {
            return BaseResponse.error(400, "Thông tin đặt món không được để trống.");
        }
        if (request.getOrderType() == null) {
            return BaseResponse.error(400, "Loại đơn không được để trống.");
        }
        if (request.getOrderType() == OrderType.TAKEAWAY) {
            return BaseResponse.error(400, "Chỉ hỗ trợ đơn dịch vụ tại phòng hoặc dùng tại nhà hàng.");
        }
        if (request.getItems() == null || request.getItems().isEmpty()) {
            return BaseResponse.error(400, "Danh sách món không được để trống.");
        }
        return null;
    }

    private BaseResponse<DonMonResponse> validateItemRequest(DonMonItemRequest itemRequest) {
        if (itemRequest == null || itemRequest.getMonAnId() == null || itemRequest.getMonAnId().isBlank()) {
            return BaseResponse.error(400, "Món ăn không được để trống.");
        }
        if (itemRequest.getQuantity() == null || itemRequest.getQuantity() <= 0) {
            return BaseResponse.error(400, "Số lượng món phải lớn hơn 0.");
        }
        return null;
    }

    private DatPhongRepository.Module3BookingInfo resolveCheckedInBooking(DonMonRequest request, String nguoiDungId) {
        if (nguoiDungId == null || nguoiDungId.isBlank()) {
            return null;
        }
        if (request.getDatPhongId() != null && !request.getDatPhongId().isBlank()) {
            return datPhongRepository.findModule3BookingByIdAndStatusAndUser(
                    request.getDatPhongId(),
                    BookingStatus.CHECKED_IN.name(),
                    nguoiDungId).orElse(null);
        }
        if (request.getBookingCode() != null && !request.getBookingCode().isBlank()) {
            return datPhongRepository.findModule3BookingByCodeAndStatusAndUser(
                    request.getBookingCode().trim(),
                    BookingStatus.CHECKED_IN.name(),
                    nguoiDungId).orElse(null);
        }
        return datPhongRepository.findModule3LatestBookingByUserAndStatus(
                nguoiDungId,
                BookingStatus.CHECKED_IN.name()).orElse(null);
    }

    /**
     * PAY-11: lượt lưu trú CHECKED_IN theo id / mã đơn / số phòng, không lọc theo
     * tài khoản người gọi.
     */
    private DatPhongRepository.Module3BookingInfo resolveCheckedInBookingForStaff(DonMonRequest request) {
        String checkedIn = BookingStatus.CHECKED_IN.name();
        if (request.getDatPhongId() != null && !request.getDatPhongId().isBlank()) {
            return datPhongRepository.findModule3BookingInfoById(request.getDatPhongId())
                    .filter(info -> checkedIn.equals(info.getStatus()))
                    .orElse(null);
        }
        if (request.getBookingCode() != null && !request.getBookingCode().isBlank()) {
            return datPhongRepository.findModule3BookingByCodeAndStatus(request.getBookingCode().trim(), checkedIn)
                    .orElse(null);
        }
        if (request.getRoomNumber() != null && !request.getRoomNumber().isBlank()) {
            return datPhongRepository.findModule3BookingByRoomNumberAndStatus(request.getRoomNumber().trim(), checkedIn)
                    .orElse(null);
        }
        return null;
    }

    private NguoiDung resolveNguoiDung(String nguoiDungId) {
        if (nguoiDungId == null || nguoiDungId.isBlank()) {
            return null;
        }
        return nguoiDungRepository.findById(nguoiDungId).orElse(null);
    }

    private boolean isReservationServingNow(DatBan datBan) {
        return isReservationServingAt(datBan, LocalDateTime.now(VIETNAM_ZONE));
    }

    static boolean isReservationServingAt(DatBan datBan, LocalDateTime currentTime) {
        if (datBan.getReservationDate() == null
                || datBan.getSlotStart() == null
                || datBan.getSlotEnd() == null
                || currentTime == null) {
            return false;
        }
        LocalDateTime end = LocalDateTime.of(datBan.getReservationDate(), datBan.getSlotEnd());
        if (!datBan.getSlotEnd().isAfter(datBan.getSlotStart())) {
            end = end.plusDays(1);
        }
        return currentTime.isBefore(end);
    }

    private String generateOrderCode() {
        String datePart = LocalDate.now(VIETNAM_ZONE).format(ORDER_CODE_DATE);
        String prefix = ORDER_CODE_PREFIX + "-" + datePart + "-";
        String lockName = "don_mon_order_code_" + datePart;
        Integer locked = donMonRepository.acquireOrderCodeLock(lockName, ORDER_CODE_LOCK_TIMEOUT_SECONDS);
        if (!Integer.valueOf(1).equals(locked)) {
            throw new IllegalStateException("Không thể tạo mã KOT vào lúc này.");
        }
        boolean releaseImmediately = !TransactionSynchronizationManager.isSynchronizationActive();
        if (!releaseImmediately) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCompletion(int status) {
                    donMonRepository.releaseOrderCodeLock(lockName);
                }
            });
        }
        try {
            String maxCode = donMonRepository.findMaxOrderCodeByPrefix(prefix);
            int nextSequence = parseDailySequence(maxCode, prefix) + 1;
            return prefix + String.format("%03d", nextSequence);
        } finally {
            if (releaseImmediately) {
                donMonRepository.releaseOrderCodeLock(lockName);
            }
        }
    }

    private int parseDailySequence(String code, String prefix) {
        if (code == null || !code.startsWith(prefix)) {
            return 0;
        }
        try {
            return Integer.parseInt(code.substring(prefix.length()));
        } catch (NumberFormatException ex) {
            return 0;
        }
    }

    private DonMonResponse toResponse(DonMon donMon) {
        String datPhongId = resolveDatPhongId(donMon);
        DatPhongRepository.Module3BookingInfo bookingInfo = datPhongId == null
                ? null
                : datPhongRepository.findModule3BookingInfoById(datPhongId).orElse(null);
        return toResponse(donMon, bookingInfo, resolveRoomServiceStay(donMon, datPhongId));
    }

    private DonMonResponse toResponse(
            DonMon donMon,
            DatPhongRepository.Module3BookingInfo bookingInfo,
            DatPhongRepository.RoomServiceStayInfo roomServiceStay) {
        String datPhongId = bookingInfo != null ? bookingInfo.getId() : resolveDatPhongId(donMon);
        return DonMonResponse.builder()
                .id(donMon.getId())
                .orderCode(donMon.getOrderCode())
                .orderType(donMon.getOrderType())
                .status(donMon.getStatus())
                .chargeToRoom(donMon.getChargeToRoom())
                .folioCharged(giaoDichSoKhachRepository.existsBySourceRefTypeAndSourceRefId(
                        SourceRefType.FOOD_ORDER,
                        donMon.getId()))
                .totalAmount(donMon.getTotalAmount())
                .note(donMon.getNote())
                .orderedAt(donMon.getOrderedAt())
                .datPhongId(datPhongId)
                .bookingCode(bookingInfo != null ? bookingInfo.getBookingCode() : null)
                .roomNumber(resolveRoomNumber(donMon, datPhongId))
                .roomContactName(roomServiceStay != null ? roomServiceStay.getContactName() : null)
                .roomContactPhoneMasked(roomServiceStay != null ? maskPhone(roomServiceStay.getContactPhone()) : null)
                .roomCheckOutDate(roomServiceStay != null ? roomServiceStay.getCheckOutDate() : null)
                .banAnId(donMon.getBanAn() != null ? donMon.getBanAn().getId() : null)
                .datBanId(donMon.getDatBan() != null ? donMon.getDatBan().getId() : null)
                .tableNumber(donMon.getBanAn() != null ? donMon.getBanAn().getTableNumber() : null)
                .items(donMon.getItems().stream().map(this::toItemResponse).toList())
                .build();
    }

    /** UC11: popup ghi nợ chỉ lấy thông tin xác minh từ projection Room Service riêng. */
    private DatPhongRepository.RoomServiceStayInfo resolveRoomServiceStay(DonMon donMon, String datPhongId) {
        if (donMon.getOrderType() != OrderType.ROOM_SERVICE || datPhongId == null || datPhongId.isBlank()) {
            return null;
        }
        return datPhongRepository.findModule3RoomServiceStayByBookingId(
                datPhongId,
                BookingStatus.CHECKED_IN.name()).orElse(null);
    }

    /** [BR-LEGAL-06] Nhân viên chỉ cần đối chiếu SĐT, không cần nhận toàn bộ dữ liệu liên hệ. */
    private String maskPhone(String phone) {
        String value = trimToNull(phone);
        if (value == null) {
            return null;
        }
        int visibleLength = Math.min(4, value.length());
        return "*".repeat(Math.max(4, value.length() - visibleLength))
                + value.substring(value.length() - visibleLength);
    }

    private String resolveDatPhongId(DonMon donMon) {
        if (donMon.getDatPhong() == null) {
            return null;
        }
        return donMon.getDatPhong().getId();
    }

    private String resolveRoomNumber(DonMon donMon, String datPhongId) {
        String deliveryRoomNumber = extractDeliveryRoomNumber(donMon.getNote());
        if (deliveryRoomNumber != null) {
            return deliveryRoomNumber;
        }
        if (datPhongId == null || datPhongId.isBlank()) {
            return null;
        }
        return datPhongRepository.findModule3RoomNumberByBookingId(datPhongId).orElse(null);
    }

    private String buildRoomServiceNote(String roomNumber, String note) {
        String delivery = ROOM_SERVICE_DELIVERY_PREFIX + roomNumber;
        String staffNote = trimToNull(note);
        if (staffNote == null || staffNote.equals(delivery)) {
            return delivery;
        }
        return staffNote.startsWith(delivery + " | ") ? staffNote : delivery + " | " + staffNote;
    }

    private String appendCancellationReason(String note, String cancellationReason) {
        String reasonNote = CANCELLATION_NOTE_PREFIX + cancellationReason;
        String normalizedNote = trimToNull(note);
        return normalizedNote == null ? reasonNote : normalizedNote + " | " + reasonNote;
    }

    /** Chuỗi này chỉ phục vụ hiển thị; phòng đã được xác minh trước khi lưu KOT. */
    private String extractDeliveryRoomNumber(String note) {
        if (note == null) {
            return null;
        }
        String prefix = note.startsWith(ROOM_SERVICE_DELIVERY_PREFIX)
                ? ROOM_SERVICE_DELIVERY_PREFIX
                : note.startsWith(LEGACY_ROOM_SERVICE_DELIVERY_PREFIX)
                        ? LEGACY_ROOM_SERVICE_DELIVERY_PREFIX
                        : null;
        if (prefix == null) {
            return null;
        }
        String roomNumber = note.substring(prefix.length());
        int separator = roomNumber.indexOf(" | ");
        String value = (separator >= 0 ? roomNumber.substring(0, separator) : roomNumber).trim();
        return value.isEmpty() ? null : value;
    }

    private DonMonItemResponse toItemResponse(ChiTietDonMon item) {
        BigDecimal lineTotal = item.getUnitPrice().multiply(BigDecimal.valueOf(item.getQuantity()));
        return DonMonItemResponse.builder()
                .id(item.getId())
                .monAnId(item.getMonAn().getId())
                .monAnName(item.getMonAn().getName())
                .quantity(item.getQuantity())
                .unitPrice(item.getUnitPrice())
                .lineTotal(lineTotal)
                .note(item.getNote())
                .build();
    }

    private MyDiningOrderResponse toMyDiningOrderResponse(DonMon donMon) {
        return MyDiningOrderResponse.builder()
                .orderCode(donMon.getOrderCode())
                .orderType(donMon.getOrderType())
                .status(donMon.getStatus())
                .totalAmount(donMon.getTotalAmount())
                .note(donMon.getNote())
                .orderedAt(donMon.getOrderedAt())
                .roomNumber(extractDeliveryRoomNumber(donMon.getNote()))
                .tableNumber(donMon.getBanAn() != null ? donMon.getBanAn().getTableNumber() : null)
                .items(donMon.getItems().stream()
                        .map(item -> MyDiningOrderItemResponse.builder()
                                .monAnName(item.getMonAn().getName())
                                .quantity(item.getQuantity())
                                .unitPrice(item.getUnitPrice())
                                .lineTotal(item.getUnitPrice().multiply(BigDecimal.valueOf(item.getQuantity())))
                                .note(item.getNote())
                                .build())
                        .toList())
                .build();
    }

    private String trimToNull(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.trim();
    }
}
