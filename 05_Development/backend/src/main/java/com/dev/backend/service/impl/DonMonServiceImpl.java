package com.dev.backend.service.impl;

import com.dev.backend.constant.enums.BookingStatus;
import com.dev.backend.constant.enums.Direction;
import com.dev.backend.constant.enums.OpenClosedStatus;
import com.dev.backend.constant.enums.OrderStatus;
import com.dev.backend.constant.enums.OrderType;
import com.dev.backend.constant.enums.SourceRefType;
import com.dev.backend.constant.enums.TransactionType;
import com.dev.backend.dto.request.DonMonItemRequest;
import com.dev.backend.dto.request.DonMonRequest;
import com.dev.backend.dto.response.BaseResponse;
import com.dev.backend.dto.response.DonMonItemResponse;
import com.dev.backend.dto.response.DonMonResponse;
import com.dev.backend.entity.BanAn;
import com.dev.backend.entity.ChiTietDatPhong;
import com.dev.backend.entity.ChiTietDonMon;
import com.dev.backend.entity.DatPhong;
import com.dev.backend.entity.DonMon;
import com.dev.backend.entity.LichSuTrangThaiDon;
import com.dev.backend.entity.MonAn;
import com.dev.backend.entity.NguoiDung;
import com.dev.backend.entity.Phong;
import com.dev.backend.entity.SoKhach;
import com.dev.backend.repository.BanAnRepository;
import com.dev.backend.repository.DatPhongRepository;
import com.dev.backend.repository.DonMonRepository;
import com.dev.backend.repository.GiaoDichSoKhachRepository;
import com.dev.backend.repository.MonAnRepository;
import com.dev.backend.repository.NguoiDungRepository;
import com.dev.backend.repository.SoKhachRepository;
import com.dev.backend.service.DonMonService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class DonMonServiceImpl implements DonMonService {

    private static final DateTimeFormatter ORDER_CODE_TIME = DateTimeFormatter.ofPattern("yyyyMMddHHmmss");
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
    private final BanAnRepository banAnRepository;
    private final NguoiDungRepository nguoiDungRepository;
    private final SoKhachRepository soKhachRepository;
    private final GiaoDichSoKhachRepository giaoDichSoKhachRepository;

    @Override
    @Transactional
    public BaseResponse<DonMonResponse> placeOrder(DonMonRequest request, String nguoiDungId) {
        BaseResponse<DonMonResponse> invalid = validateBaseRequest(request);
        if (invalid != null) {
            return invalid;
        }

        DatPhong datPhong = null;
        BanAn banAn = null;

        if (request.getOrderType() == OrderType.ROOM_SERVICE) {
            datPhong = resolveCheckedInBooking(request, nguoiDungId);
            if (datPhong == null) {
                return BaseResponse.error(400, "Room Service chi ap dung cho booking CHECKED_IN cua tai khoan hien tai");
            }
        }

        if (request.getOrderType() == OrderType.DINE_IN) {
            if (request.getBanAnId() == null || request.getBanAnId().isBlank()) {
                return BaseResponse.error(400, "Dine-in phai chon ban an");
            }
            banAn = banAnRepository.findById(request.getBanAnId()).orElse(null);
            if (banAn == null || !Boolean.TRUE.equals(banAn.getIsActive())) {
                return BaseResponse.error(404, "Khong tim thay ban an dang hoat dong");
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
                return BaseResponse.error(404, "Khong tim thay mon an: " + itemRequest.getMonAnId());
            }
            if (!Boolean.TRUE.equals(monAn.getIsAvailable())
                    || monAn.getNhomMonAn() == null
                    || !Boolean.TRUE.equals(monAn.getNhomMonAn().getIsActive())) {
                return BaseResponse.error(400, "Mon an hien khong kha dung: " + monAn.getName());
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

        DonMon donMon = DonMon.builder()
                .orderCode(generateOrderCode())
                .orderType(request.getOrderType())
                .datPhong(datPhong)
                .banAn(banAn)
                .nguoiDung(resolveNguoiDung(nguoiDungId))
                .status(OrderStatus.PENDING)
                .chargeToRoom(Boolean.TRUE.equals(request.getChargeToRoom()) && datPhong != null)
                .totalAmount(totalAmount)
                .note(trimToNull(request.getNote()))
                .items(details)
                .build();

        details.forEach(detail -> detail.setDonMon(donMon));
        DonMon saved = donMonRepository.save(donMon);
        return BaseResponse.<DonMonResponse>builder()
                .code(201)
                .msg("Dat mon thanh cong")
                .data(toResponse(saved))
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public BaseResponse<List<DonMonResponse>> getKitchenOrders(OrderStatus status) {
        List<DonMon> orders = status == null
                ? donMonRepository.findAllByOrderByOrderedAtDesc()
                : donMonRepository.findByStatusOrderByOrderedAtDesc(status);
        return BaseResponse.success(orders.stream().map(this::toResponse).toList());
    }

    @Override
    @Transactional
    public BaseResponse<DonMonResponse> updateStatus(String id, OrderStatus targetStatus, String nguoiDungId) {
        if (targetStatus == null) {
            return BaseResponse.error(400, "Trang thai dich khong duoc de trong");
        }

        DonMon donMon = donMonRepository.findById(id).orElse(null);
        if (donMon == null) {
            return BaseResponse.error(404, "Khong tim thay don mon");
        }

        OrderStatus currentStatus = donMon.getStatus();
        if (!ALLOWED_TRANSITIONS.getOrDefault(currentStatus, List.of()).contains(targetStatus)) {
            return BaseResponse.error(400, "Khong the chuyen trang thai tu " + currentStatus + " sang " + targetStatus);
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

        return BaseResponse.success(toResponse(donMonRepository.save(donMon)));
    }

    @Override
    @Transactional
    public BaseResponse<DonMonResponse> chargeToRoom(String id, String nguoiDungId) {
        DonMon donMon = donMonRepository.findById(id).orElse(null);
        if (donMon == null) {
            return BaseResponse.error(404, "Khong tim thay don mon");
        }
        if (donMon.getOrderType() != OrderType.ROOM_SERVICE) {
            return BaseResponse.error(400, "Chi co the tinh Room Service vao hoa don phong.");
        }
        if (donMon.getStatus() != OrderStatus.SERVED) {
            return BaseResponse.error(400, "Chi co the tinh vao hoa don phong sau khi don da duoc phuc vu.");
        }
        if (!Boolean.TRUE.equals(donMon.getChargeToRoom()) || donMon.getDatPhong() == null) {
            return BaseResponse.error(400, "Don mon khong lien ket luot luu tru de tinh phi.");
        }
        if (donMon.getDatPhong().getStatus() != BookingStatus.CHECKED_IN) {
            return BaseResponse.error(400, "Khach hien khong co luot luu tru dang check-in de tinh phi.");
        }
        if (giaoDichSoKhachRepository.existsBySourceRefTypeAndSourceRefId(SourceRefType.FOOD_ORDER, donMon.getId())) {
            return BaseResponse.error(400, "Don mon nay da duoc tinh vao hoa don phong truoc do.");
        }

        SoKhach soKhach = soKhachRepository
                .findByDatPhong_IdAndStatus(donMon.getDatPhong().getId(), OpenClosedStatus.OPEN)
                .orElse(null);
        if (soKhach == null) {
            return BaseResponse.error(400, "Khong tim thay hoa don luu tru dang mo cho khach.");
        }

        giaoDichSoKhachRepository.insertFolioTransaction(
                soKhach.getId(),
                TransactionType.FNB.name(),
                Direction.DEBIT.name(),
                donMon.getTotalAmount(),
                "Dich vu an uong - don " + donMon.getOrderCode(),
                SourceRefType.FOOD_ORDER.name(),
                donMon.getId(),
                LocalDate.now(),
                trimToNull(nguoiDungId));

        return BaseResponse.success(toResponse(donMon));
    }

    private BaseResponse<DonMonResponse> validateBaseRequest(DonMonRequest request) {
        if (request == null) {
            return BaseResponse.error(400, "Thong tin dat mon khong duoc de trong");
        }
        if (request.getOrderType() == null) {
            return BaseResponse.error(400, "Loai order khong duoc de trong");
        }
        if (request.getOrderType() == OrderType.TAKEAWAY) {
            return BaseResponse.error(400, "UC11 chi ho tro ROOM_SERVICE hoac DINE_IN");
        }
        if (request.getItems() == null || request.getItems().isEmpty()) {
            return BaseResponse.error(400, "Danh sach mon khong duoc de trong");
        }
        return null;
    }

    private BaseResponse<DonMonResponse> validateItemRequest(DonMonItemRequest itemRequest) {
        if (itemRequest == null || itemRequest.getMonAnId() == null || itemRequest.getMonAnId().isBlank()) {
            return BaseResponse.error(400, "Mon an khong duoc de trong");
        }
        if (itemRequest.getQuantity() == null || itemRequest.getQuantity() <= 0) {
            return BaseResponse.error(400, "So luong mon phai lon hon 0");
        }
        return null;
    }

    private DatPhong resolveCheckedInBooking(DonMonRequest request, String nguoiDungId) {
        if (nguoiDungId == null || nguoiDungId.isBlank()) {
            return null;
        }
        if (request.getDatPhongId() != null && !request.getDatPhongId().isBlank()) {
            return datPhongRepository.findByIdAndStatusAndNguoiDung_Id(
                    request.getDatPhongId(),
                    BookingStatus.CHECKED_IN,
                    nguoiDungId).orElse(null);
        }
        if (request.getBookingCode() != null && !request.getBookingCode().isBlank()) {
            return datPhongRepository.findByBookingCodeAndStatusAndNguoiDung_Id(
                    request.getBookingCode().trim(),
                    BookingStatus.CHECKED_IN,
                    nguoiDungId).orElse(null);
        }
        return datPhongRepository.findFirstByNguoiDung_IdAndStatusOrderByCheckInDateDesc(
                nguoiDungId,
                BookingStatus.CHECKED_IN).orElse(null);
    }

    private NguoiDung resolveNguoiDung(String nguoiDungId) {
        if (nguoiDungId == null || nguoiDungId.isBlank()) {
            return null;
        }
        return nguoiDungRepository.findById(nguoiDungId).orElse(null);
    }

    private String generateOrderCode() {
        for (int i = 0; i < 5; i++) {
            String suffix = UUID.randomUUID().toString().replace("-", "").substring(0, 4).toUpperCase();
            String code = "FO" + LocalDateTime.now().format(ORDER_CODE_TIME) + suffix;
            if (!donMonRepository.existsByOrderCode(code)) {
                return code;
            }
        }
        throw new IllegalStateException("Khong the tao ma don mon");
    }

    private DonMonResponse toResponse(DonMon donMon) {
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
                .datPhongId(donMon.getDatPhong() != null ? donMon.getDatPhong().getId() : null)
                .bookingCode(donMon.getDatPhong() != null ? donMon.getDatPhong().getBookingCode() : null)
                .roomNumber(resolveRoomNumber(donMon))
                .banAnId(donMon.getBanAn() != null ? donMon.getBanAn().getId() : null)
                .tableNumber(donMon.getBanAn() != null ? donMon.getBanAn().getTableNumber() : null)
                .items(donMon.getItems().stream().map(this::toItemResponse).toList())
                .build();
    }

    private String resolveRoomNumber(DonMon donMon) {
        if (donMon.getDatPhong() == null
                || donMon.getDatPhong().getDetails() == null
                || donMon.getDatPhong().getDetails().isEmpty()) {
            return null;
        }
        return donMon.getDatPhong().getDetails().stream()
                .map(ChiTietDatPhong::getPhong)
                .filter(phong -> phong != null && phong.getRoomNumber() != null)
                .map(Phong::getRoomNumber)
                .findFirst()
                .orElse(null);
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

    private String trimToNull(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.trim();
    }
}
