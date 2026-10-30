package com.dev.backend.service.impl;

import com.dev.backend.constant.enums.AuditAction;
import com.dev.backend.constant.enums.BookingStatus;
import com.dev.backend.constant.enums.Direction;
import com.dev.backend.constant.enums.InvoiceStatus;
import com.dev.backend.constant.enums.OrderStatus;
import com.dev.backend.constant.enums.OrderType;
import com.dev.backend.constant.enums.PaymentMethod;
import com.dev.backend.constant.enums.PaymentScope;
import com.dev.backend.constant.enums.PaymentStatus;
import com.dev.backend.constant.enums.SessionPaymentStatus;
import com.dev.backend.constant.enums.SourceRefType;
import com.dev.backend.constant.enums.TableReservationStatus;
import com.dev.backend.constant.enums.TransactionType;
import com.dev.backend.dto.response.BaseResponse;
import com.dev.backend.dto.response.DonMonItemResponse;
import com.dev.backend.dto.response.FolioResponse;
import com.dev.backend.dto.response.HoaDonPhienBanKotResponse;
import com.dev.backend.dto.response.HoaDonPhienBanResponse;
import com.dev.backend.dto.response.ThanhToanResponse;
import com.dev.backend.entity.ChiTietDatPhong;
import com.dev.backend.entity.ChiTietDonMon;
import com.dev.backend.entity.DatBan;
import com.dev.backend.entity.DatPhong;
import com.dev.backend.entity.DonMon;
import com.dev.backend.entity.ThanhToan;
import com.dev.backend.exception.customize.CommonException;
import com.dev.backend.repository.DatBanRepository;
import com.dev.backend.repository.DonMonRepository;
import com.dev.backend.repository.GiaoDichSoKhachRepository;
import com.dev.backend.repository.ThanhToanRepository;
import com.dev.backend.service.AuditLogService;
import com.dev.backend.service.FolioService;
import com.dev.backend.service.HoaDonPhienBanService;
import com.dev.backend.service.payment.ThanhToanFactory;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Slf4j
@Service
@RequiredArgsConstructor
public class HoaDonPhienBanServiceImpl implements HoaDonPhienBanService {

    private static final Set<PaymentMethod> SUPPORTED_METHODS =
            EnumSet.of(PaymentMethod.CASH, PaymentMethod.CARD, PaymentMethod.BANK_TRANSFER);
    /** KOT chỉ gọi được khi SEATED; phiên đã COMPLETED vẫn có thể còn nợ hóa đơn. */
    private static final Set<TableReservationStatus> PAYABLE_SESSION_STATUSES =
            EnumSet.of(TableReservationStatus.SEATED, TableReservationStatus.COMPLETED);

    private final DatBanRepository datBanRepository;
    private final DonMonRepository donMonRepository;
    private final ThanhToanRepository thanhToanRepository;
    private final GiaoDichSoKhachRepository giaoDichSoKhachRepository;
    private final ThanhToanFactory thanhToanFactory;
    private final FolioService folioService;
    private final AuditLogService auditLogService;
    private final com.dev.backend.repository.DatPhongRepository datPhongRepository;

    @Override
    @Transactional(readOnly = true)
    public BaseResponse<HoaDonPhienBanResponse> getInvoice(String datBanId) {
        if (datBanId == null || datBanId.isBlank()) {
            return BaseResponse.error(400, "Mã phiên đặt bàn không được để trống");
        }

        DatBan datBan = datBanRepository.findById(datBanId).orElse(null);
        if (datBan == null) {
            return BaseResponse.error(404, "Không tìm thấy phiên đặt bàn");
        }
        if (datBan.getStatus() == TableReservationStatus.CANCELLED
                || datBan.getStatus() == TableReservationStatus.NO_SHOW) {
            return BaseResponse.error(422, "Phiên đặt bàn không còn hiệu lực");
        }
        return BaseResponse.success(toResponse(taiPhienBan(datBan)));
    }

    @Override
    @Transactional
    public BaseResponse<HoaDonPhienBanResponse> thanhToan(String datBanId, PaymentMethod method, String nguoiDungId) {
        if (method == null) {
            throw new CommonException(HttpStatus.BAD_REQUEST, "Phương thức thanh toán không được để trống");
        }
        if (!SUPPORTED_METHODS.contains(method)) {
            throw new CommonException(HttpStatus.BAD_REQUEST, "Hóa đơn phiên bàn chỉ hỗ trợ tiền mặt, thẻ hoặc chuyển khoản");
        }
        DatBan datBan = khoaPhienCoTheThanhToan(datBanId);
        PhienBan phien = taiPhienBan(datBan);
        assertConNo(phien);

        if (method == PaymentMethod.BANK_TRANSFER) {
            ThanhToan pending = phien.pending();
            // Mở lại modal thì trả đúng QR cũ; QR quá hạn hoặc lệch số tiền (vừa gọi thêm món) thì tạo mã mới
            if (pending == null || !conDungDuoc(pending, phien.outstanding())) {
                if (pending != null) {
                    huyYeuCauDangCho(pending);
                }
                thanhToanFactory.taoChoPhienBan(phien.kotNeo(), phien.outstanding());
            }
            return BaseResponse.success(toResponse(taiPhienBan(datBan)));
        }

        // Thu tại quầy thắng QR đang chờ: hủy QR để khách chuyển khoản muộn không bị ghi nhận 2 lần
        huyCacYeuCauDangCho(phien);
        ThanhToan paid = thanhToanFactory.ghiNhanThuPhienBan(phien.kotNeo(), method, phien.outstanding());
        auditLogService.log(AuditAction.PAYMENT_COUNTER_CONFIRMED, "DAT_BAN", datBan.getId(),
                "scope=FNB_DIRECT, method=" + method + ", paymentCode=" + paid.getPaymentCode()
                        + ", amount=" + paid.getAmount());
        return BaseResponse.success(toResponse(taiPhienBan(datBan)));
    }

    @Override
    @Transactional
    public BaseResponse<HoaDonPhienBanResponse> ghiNoPhong(String datBanId, String nguoiDungId) {
        return ghiNoPhong(datBanId, null, nguoiDungId);
    }

    @Override
    @Transactional
    public BaseResponse<HoaDonPhienBanResponse> ghiNoPhong(String datBanId, String datPhongId, String nguoiDungId) {
        DatBan datBan = khoaPhienCoTheThanhToan(datBanId);
        PhienBan phien = taiPhienBan(datBan);
        assertConNo(phien);

        DatPhong datPhong = null;
        if (datPhongId != null && !datPhongId.isBlank()) {
            datPhong = datPhongRepository.findById(datPhongId)
                    .orElseThrow(() -> new CommonException(HttpStatus.NOT_FOUND, "Không tìm thấy thông tin đặt phòng để ghi nợ"));
            if (datPhong.getStatus() != BookingStatus.CHECKED_IN) {
                throw new CommonException(HttpStatus.BAD_REQUEST, "Chỉ có thể gộp vào phòng của khách đang lưu trú (CHECKED_IN)");
            }
            if (datBan.getDatPhong() == null) {
                datBan.setDatPhong(datPhong);
                datBanRepository.save(datBan);
            }
        } else {
            datPhong = timPhongDangLuuTru(phien);
        }

        if (datPhong == null) {
            throw new CommonException(HttpStatus.UNPROCESSABLE_ENTITY,
                    "Phiên bàn chưa được liên kết với phòng lưu trú. Vui lòng chọn phòng để gộp vào Folio!");
        }

        huyCacYeuCauDangCho(phien);
        FolioResponse folio = folioService.autoCreateFolioForCheckedInBooking(datPhong);
        BigDecimal charged = BigDecimal.ZERO;
        List<DonMon> chargedOrders = new ArrayList<>();
        for (DonMon order : phien.orders()) {
            if (phien.roomChargedIds().contains(order.getId())) {
                continue;
            }
            BigDecimal amount = tongTienKot(order);
            // sourceRefId = KOT giống luồng ghi nợ Room Service — chống ghi nợ trùng và để màn billing nhận ra
            giaoDichSoKhachRepository.insertFolioTransaction(
                    folio.getId(),
                    TransactionType.FNB.name(),
                    Direction.DEBIT.name(),
                    amount,
                    "Dịch vụ ăn uống tại bàn (Dine-in)",
                    SourceRefType.FOOD_ORDER.name(),
                    order.getId(),
                    LocalDate.now(),
                    blankToNull(nguoiDungId));
            order.setChargeToRoom(true);
            order.setDatPhong(datPhong);
            chargedOrders.add(order);
            charged = charged.add(amount);
        }
        donMonRepository.saveAll(chargedOrders);
        auditLogService.log(AuditAction.FNB_SESSION_CHARGED_TO_ROOM, "DAT_BAN", datBan.getId(),
                "datPhong=" + datPhong.getBookingCode() + ", folio=" + folio.getFolioNumber() + ", amount=" + charged);
        return BaseResponse.success(toResponse(taiPhienBan(datBan)));
    }

    @Override
    @Transactional
    public void xacNhanDaThanhToan(ThanhToan thanhToan) {
        DonMon kotNeo = thanhToan.getDonMon();
        if (kotNeo == null || kotNeo.getDatBan() == null) {
            log.warn("Thanh toán {} FNB_DIRECT không gắn phiên bàn — bỏ qua cập nhật phiên", thanhToan.getPaymentCode());
            return;
        }
        // Thanh toán chuyển khoản chỉ cập nhật hóa đơn; nhân viên chủ động kết thúc bàn sau đó.
    }

    // ─────────────────────────────────────────────────────────────────────

    /**
     * Khóa dòng dat_ban NGAY câu đầu tiên: các lần thu song song trên cùng phiên chạy tuần tự và
     * snapshot đọc sau đó đã thấy thanh toán của lần trước — không thu 2 lần.
     */
    private DatBan khoaPhienCoTheThanhToan(String datBanId) {
        if (datBanId == null || datBanId.isBlank()) {
            throw new CommonException(HttpStatus.BAD_REQUEST, "Mã phiên đặt bàn không được để trống");
        }
        DatBan datBan = datBanRepository.findByIdForUpdate(datBanId)
                .orElseThrow(() -> new CommonException(HttpStatus.NOT_FOUND, "Không tìm thấy phiên đặt bàn"));
        if (!PAYABLE_SESSION_STATUSES.contains(datBan.getStatus())) {
            throw new CommonException(HttpStatus.UNPROCESSABLE_ENTITY,
                    "Chỉ thanh toán được phiên bàn đang phục vụ hoặc đã hoàn tất");
        }
        return datBan;
    }

    private void assertConNo(PhienBan phien) {
        if (phien.orders().isEmpty() || phien.total().signum() <= 0) {
            throw new CommonException(HttpStatus.UNPROCESSABLE_ENTITY, "Phiên chưa có món nào để thanh toán");
        }
        SessionPaymentStatus status = phien.paymentStatus();
        if (status == SessionPaymentStatus.PAID) {
            throw new CommonException(HttpStatus.CONFLICT, "Hóa đơn phiên bàn đã được thanh toán");
        }
        if (status == SessionPaymentStatus.CHARGED_TO_ROOM) {
            throw new CommonException(HttpStatus.CONFLICT, "Hóa đơn phiên bàn đã được ghi nợ vào phòng");
        }
    }

    private void huyCacYeuCauDangCho(PhienBan phien) {
        for (ThanhToan payment : phien.payments()) {
            if (payment.getStatus() == PaymentStatus.INITIATED) {
                huyYeuCauDangCho(payment);
            }
        }
    }

    /** Khóa cùng dòng với PaymentConfirmer: tiền vừa về thì dừng lại thay vì thu thêm lần nữa. */
    private void huyYeuCauDangCho(ThanhToan pending) {
        ThanhToan locked = thanhToanRepository.lockByPaymentCode(pending.getPaymentCode()).orElse(pending);
        if (locked.getStatus() == PaymentStatus.SUCCEEDED) {
            throw new CommonException(HttpStatus.CONFLICT, "Hóa đơn vừa được thanh toán chuyển khoản thành công");
        }
        if (locked.getStatus() == PaymentStatus.INITIATED) {
            locked.setStatus(PaymentStatus.FAILED);
            thanhToanRepository.save(locked);
        }
    }

    private boolean conDungDuoc(ThanhToan pending, BigDecimal outstanding) {
        ThanhToanResponse info = thanhToanFactory.toResponse(pending);
        boolean expired = info.getExpiresAt() != null && info.getExpiresAt().isBefore(LocalDateTime.now());
        return !expired && pending.getAmount().compareTo(thanhToanFactory.soTienCanThu(outstanding)) == 0;
    }

    @Override
    @Transactional(readOnly = true)
    public boolean isSessionSettled(DatBan datBan) {
        if (datBan == null || datBan.getId() == null) {
            return false;
        }
        SessionPaymentStatus paymentStatus = taiPhienBan(datBan).paymentStatus();
        return paymentStatus == SessionPaymentStatus.PAID
                || paymentStatus == SessionPaymentStatus.CHARGED_TO_ROOM;
    }

    @Override
    @Transactional(readOnly = true)
    public boolean canCompleteSession(DatBan datBan) {
        if (datBan == null || datBan.getId() == null) {
            return false;
        }
        PhienBan phien = taiPhienBan(datBan);
        SessionPaymentStatus paymentStatus = phien.paymentStatus();
        return phien.total().signum() == 0
                || paymentStatus == SessionPaymentStatus.PAID
                || paymentStatus == SessionPaymentStatus.CHARGED_TO_ROOM;
    }

    /** Khách đang lưu trú: ưu tiên phòng gắn với đặt bàn, sau đó tới phòng gắn với KOT. */
    private DatPhong timPhongDangLuuTru(PhienBan phien) {
        List<DatPhong> candidates = new ArrayList<>();
        if (phien.datBan().getDatPhong() != null) {
            candidates.add(phien.datBan().getDatPhong());
        }
        phien.orders().stream().map(DonMon::getDatPhong).filter(dp -> dp != null).forEach(candidates::add);
        return candidates.stream()
                .filter(dp -> dp.getStatus() == BookingStatus.CHECKED_IN)
                .findFirst()
                .orElse(null);
    }

    private PhienBan taiPhienBan(DatBan datBan) {
        List<DonMon> orders = donMonRepository.findInvoiceOrdersByDatBanId(datBan.getId()).stream()
                .filter(order -> order.getOrderType() == OrderType.DINE_IN && order.getStatus() != OrderStatus.CANCELLED)
                .toList();
        List<String> orderIds = orders.stream().map(DonMon::getId).toList();
        Set<String> roomChargedIds = orderIds.isEmpty() ? Set.of()
                : new HashSet<>(giaoDichSoKhachRepository.findSourceRefIds(SourceRefType.FOOD_ORDER, orderIds));
        List<ThanhToan> payments = thanhToanRepository
                .findByPaymentScopeAndDonMon_DatBan_IdOrderByCreatedAtDesc(PaymentScope.FNB_DIRECT, datBan.getId());
        return new PhienBan(datBan, orders, roomChargedIds, payments);
    }

    private HoaDonPhienBanResponse toResponse(PhienBan phien) {
        DatBan datBan = phien.datBan();
        List<HoaDonPhienBanKotResponse> kots = mapKots(phien.orders());
        SessionPaymentStatus paymentStatus = phien.paymentStatus();
        ThanhToan paid = phien.succeeded();
        ThanhToan pending = phien.pending();
        DatPhong roomStay = timPhongDangLuuTru(phien);
        boolean settled = paymentStatus == SessionPaymentStatus.PAID
                || paymentStatus == SessionPaymentStatus.CHARGED_TO_ROOM;
        BigDecimal directAmount = phien.total().subtract(phien.roomChargedAmount());

        return HoaDonPhienBanResponse.builder()
                .datBanId(datBan.getId())
                .sessionStatus(datBan.getStatus())
                .reservationDate(datBan.getReservationDate())
                .slotStart(datBan.getSlotStart())
                .slotEnd(datBan.getSlotEnd())
                .tableNumber(datBan.getBanAn() == null ? null : datBan.getBanAn().getTableNumber())
                .zone(datBan.getBanAn() == null ? null : datBan.getBanAn().getZone())
                .contactName(datBan.getContactName())
                .contactPhone(datBan.getContactPhone())
                .id(null)
                .invoiceNumber(null)
                .status(settled ? InvoiceStatus.PAID
                        : phien.total().signum() > 0 ? InvoiceStatus.ISSUED : InvoiceStatus.DRAFT)
                .createdAt(null)
                .updatedAt(null)
                .kots(kots)
                .totalAmount(phien.total())
                .paymentStatus(paymentStatus)
                // Chế độ test SePay: QR chỉ thu số tiền nhỏ nhưng hóa đơn vẫn tính là trả đủ (giống đặt phòng / tour)
                .paidAmount(paid != null ? directAmount : BigDecimal.ZERO)
                .roomChargedAmount(phien.roomChargedAmount())
                .outstandingAmount(settled ? BigDecimal.ZERO : phien.outstanding())
                .paidMethod(paid != null ? paid.getMethod() : null)
                .paymentCode(paid != null ? paid.getPaymentCode() : null)
                .paidAt(paid != null ? paid.getPaidAt() : null)
                .pendingPayment(pending != null ? thanhToanFactory.toResponse(pending) : null)
                .chargeToRoomAvailable(!settled && roomStay != null && phien.total().signum() > 0)
                .roomBookingCode(roomStay != null ? roomStay.getBookingCode() : null)
                .roomNumber(roomStay != null ? soPhong(roomStay) : null)
                .build();
    }

    private static String soPhong(DatPhong datPhong) {
        return datPhong.getDetails().stream()
                .map(ChiTietDatPhong::getPhong)
                .filter(phong -> phong != null)
                .map(phong -> phong.getRoomNumber())
                .findFirst()
                .orElse(null);
    }

    private static BigDecimal tongTienKot(DonMon order) {
        return order.getItems().stream()
                .map(item -> item.getUnitPrice().multiply(BigDecimal.valueOf(item.getQuantity())))
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value;
    }

    private List<HoaDonPhienBanKotResponse> mapKots(List<DonMon> orders) {
        List<HoaDonPhienBanKotResponse> kots = new ArrayList<>();
        for (DonMon order : orders) {
            List<DonMonItemResponse> items = new ArrayList<>();
            BigDecimal kotTotal = BigDecimal.ZERO;
            for (ChiTietDonMon item : order.getItems()) {
                BigDecimal unitPrice = item.getUnitPrice();
                BigDecimal lineTotal = unitPrice.multiply(BigDecimal.valueOf(item.getQuantity()));
                kotTotal = kotTotal.add(lineTotal);
                items.add(DonMonItemResponse.builder()
                        .id(item.getId())
                        .monAnId(item.getMonAn().getId())
                        .monAnName(item.getMonAn().getName())
                        .quantity(item.getQuantity())
                        .unitPrice(unitPrice)
                        .lineTotal(lineTotal)
                        .note(item.getNote())
                        .build());
            }
            kots.add(HoaDonPhienBanKotResponse.builder()
                    .id(order.getId())
                    .orderCode(order.getOrderCode())
                    .status(order.getStatus())
                    .orderedAt(order.getOrderedAt())
                    .totalAmount(kotTotal)
                    .note(order.getNote())
                    .items(items)
                    .build());
        }
        return kots;
    }

    /** Ảnh chụp 1 phiên bàn: KOT hợp lệ, KOT đã ghi nợ phòng và các thanh toán FNB_DIRECT (mới nhất trước). */
    private record PhienBan(DatBan datBan, List<DonMon> orders, Set<String> roomChargedIds, List<ThanhToan> payments) {

        BigDecimal total() {
            return orders.stream().map(HoaDonPhienBanServiceImpl::tongTienKot).reduce(BigDecimal.ZERO, BigDecimal::add);
        }

        BigDecimal roomChargedAmount() {
            return orders.stream()
                    .filter(order -> roomChargedIds.contains(order.getId()))
                    .map(HoaDonPhienBanServiceImpl::tongTienKot)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
        }

        BigDecimal outstanding() {
            return total().subtract(roomChargedAmount()).max(BigDecimal.ZERO);
        }

        DonMon kotNeo() {
            return orders.get(0);
        }

        ThanhToan succeeded() {
            return payments.stream().filter(p -> p.getStatus() == PaymentStatus.SUCCEEDED).findFirst().orElse(null);
        }

        ThanhToan pending() {
            return payments.stream().filter(p -> p.getStatus() == PaymentStatus.INITIATED).findFirst().orElse(null);
        }

        SessionPaymentStatus paymentStatus() {
            if (succeeded() != null) {
                return SessionPaymentStatus.PAID;
            }
            if (total().signum() > 0 && outstanding().signum() == 0) {
                return SessionPaymentStatus.CHARGED_TO_ROOM;
            }
            return pending() != null ? SessionPaymentStatus.PENDING_TRANSFER : SessionPaymentStatus.UNPAID;
        }
    }
}
