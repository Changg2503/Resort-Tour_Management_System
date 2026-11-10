package com.dev.backend.service.impl;

import com.dev.backend.constant.enums.*;
import com.dev.backend.dto.request.CheckInRequest;
import com.dev.backend.dto.request.ChiTietPhongGanDto;
import com.dev.backend.dto.request.DatPhongCreateRequest;
import com.dev.backend.dto.request.KiemTraCccdRequest;
import com.dev.backend.dto.response.BaseResponsePaging;
import com.dev.backend.dto.response.ChiTietDatPhongResponse;
import com.dev.backend.dto.response.DatPhongResponse;
import com.dev.backend.dto.response.FolioResponse;
import com.dev.backend.dto.response.KiemTraCccdResponse;
import com.dev.backend.entity.*;
import com.dev.backend.exception.customize.CommonException;
import com.dev.backend.repository.*;
import com.dev.backend.security.SecurityUtils;
import com.dev.backend.security.crypto.CryptoService;
import com.dev.backend.service.AuditLogService;
import com.dev.backend.service.BookingEmailService;
import com.dev.backend.service.ConsentService;
import com.dev.backend.service.DatPhongService;
import com.dev.backend.service.FolioService;
import com.dev.backend.service.HoSoKhachService;
import com.dev.backend.service.KhaiBaoLuuTruService;
import com.dev.backend.service.payment.ThanhToanFactory;
import com.dev.backend.util.GiayToUtils;
import com.dev.backend.util.QueryUtils;
import jakarta.persistence.criteria.Predicate;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class DatPhongServiceImpl implements DatPhongService {

    /**
     * PAY-12: tối đa số đơn chờ thanh toán cùng email / SĐT (chống spam giữ phòng).
     */
    private static final int MAX_PENDING_PER_CONTACT = 2;

    private final DatPhongRepository datPhongRepository;
    private final HangPhongRepository hangPhongRepository;
    private final PhongRepository phongRepository;
    private final ChiTietDatPhongRepository chiTietDatPhongRepository;
    private final NguoiDungRepository nguoiDungRepository;
    private final KhaiBaoLuuTruService khaiBaoLuuTruService;
    // UC02: mã hóa CCCD (BR-LEGAL-01), consent IP thật (BR-LEGAL-02), audit
    // (BR-LEGAL-05)
    private final CryptoService cryptoService;
    private final ConsentService consentService;
    private final AuditLogService auditLogService;
    private final FolioService folioService;
    private final ThanhToanFactory thanhToanFactory;
    private final ThanhToanRepository thanhToanRepository;
    private final TonKhoPhongRepository tonKhoPhongRepository;
    private final BookingEmailService bookingEmailService;

    @Override
    @Transactional
    public DatPhongResponse taoDatPhong(DatPhongCreateRequest request, String username) {
        return taoDatPhongInternal(request, username, !isBookingStaff());
    }

    @Override
    @Transactional
    public DatPhongResponse taoDatPhongTaiQuay(DatPhongCreateRequest request, String staffUsername) {
        return taoDatPhongInternal(request, staffUsername, false);
    }

    private DatPhongResponse taoDatPhongInternal(DatPhongCreateRequest request, String username, boolean donOnline) {
        // Backend Validation
        LocalDate today = LocalDate.now();
        if (request.getCheckInDate() == null || request.getCheckInDate().isBefore(today)) {
            throw new CommonException("Ngày nhận phòng không được trước ngày hôm nay (" + today + ")");
        }
        if (request.getCheckOutDate() == null || !request.getCheckOutDate().isAfter(request.getCheckInDate())) {
            throw new CommonException("Ngày trả phòng (Check-out) phải sau ngày nhận phòng (Check-in)");
        }
        if (request.getNumAdults() == null || request.getNumAdults() < 1) {
            throw new CommonException("Số lượng người lớn phải lớn hơn hoặc bằng 1");
        }
        if (request.getNumChildren() == null || request.getNumChildren() < 0) {
            throw new CommonException("Số lượng trẻ em không được là số âm");
        }
        // Đơn online (khách tự đặt, có hoặc không có tài khoản) phải thanh toán 100%
        // qua SePay; email bắt buộc để khách tra cứu đơn (PAY-08, PAY-10).
        // Đơn lễ tân tạo trực tiếp tại quầy (Walk-in) thì không bắt buộc email, chỉ bắt buộc số điện thoại.
        if (request.getContactPhone() != null && !request.getContactPhone().isBlank()) {
            if (!request.getContactPhone().matches("^0[0-9]{9,10}$")) {
                throw new CommonException(
                        "Số điện thoại liên hệ phải là số điện thoại Việt Nam hợp lệ (10 - 11 chữ số, bắt đầu bằng số 0)");
            }
        } else if (!donOnline) {
            throw new CommonException("Số điện thoại liên hệ không được để trống khi đặt tại quầy");
        }
        if (donOnline) {
            if (!Boolean.TRUE.equals(request.getConsentAccepted())) {
                throw new CommonException(HttpStatus.UNPROCESSABLE_ENTITY, "Bạn cần đồng ý với Điều khoản bảo vệ dữ liệu cá nhân");
            }
            if (request.getContactEmail() == null || request.getContactEmail().isBlank()) {
                throw new CommonException("Email liên hệ là bắt buộc để nhận mã đơn và xác nhận đặt phòng");
            }
            assertPendingLimit(request.getContactEmail(), request.getContactPhone());
        }
        // CCCD/Hộ chiếu: tại quầy Lễ tân nhập theo Luật Cư trú; online thì kiểm tra định dạng
        String idNumber = request.getIdNumber() != null && !request.getIdNumber().isBlank()
                ? CryptoService.normalizeIdNumber(request.getIdNumber())
                : null;
        if (idNumber != null) {
            String loiGiayTo = GiayToUtils.loiDinhDang(request.getIdType(), idNumber, null);
            if (loiGiayTo != null) throw new CommonException(loiGiayTo);
        }
        HangPhong hangPhong = hangPhongRepository.findById(request.getHangPhongId())
                .orElseThrow(() -> new CommonException("Hạng phòng không tồn tại: " + request.getHangPhongId()));

        NguoiDung nguoiDung = null;
        if (username != null && !username.isBlank()) {
            nguoiDung = nguoiDungRepository.findByEmail(username).orElse(null);
        }

        // BR-LEGAL-02 & Luật Cư trú:
        // - Đơn Online: Chỉ nhận số giấy tờ khi chính khách đã đăng nhập (GUEST) tự đặt và đồng ý tường minh (consent).
        // - Đơn Tại Quầy (Walk-in, !donOnline): Khách làm thủ tục nhận phòng trực tiếp tại quầy, lễ tân nhập CCCD
        //   để khai báo lưu trú theo Luật Cư trú (căn cứ pháp lý: LUAT_CU_TRU), không cần tài khoản online / consent.
        DongYDuLieu consent = null;
        if (donOnline) {
            if (idNumber != null) {
                assertIdNumberAllowedAtBooking(request);
            }
            if (nguoiDung != null && Boolean.TRUE.equals(request.getConsentAccepted())
                    && SecurityUtils.hasAnyRole("GUEST")) {
                consent = consentService.grant(nguoiDung, ConsentType.IDENTITY_DOCUMENT);
            }
            if (idNumber != null && consent == null) {
                // Phòng thủ: không có bản ghi consent thì tuyệt đối không lưu số giấy tờ cho đơn online
                throw new CommonException(HttpStatus.UNPROCESSABLE_ENTITY, HoSoKhachService.CONSENT_REQUIRED_MESSAGE);
            }
        }

        // Tính số đêm lưu trú
        long nights = ChronoUnit.DAYS.between(request.getCheckInDate(), request.getCheckOutDate());
        if (nights <= 0) {
            nights = 1;
        }

        List<String> hangPhongIdList = request.getHangPhongIds() != null && !request.getHangPhongIds().isEmpty()
                ? request.getHangPhongIds()
                : List.of(request.getHangPhongId());

        BigDecimal grandTotal = BigDecimal.ZERO;
        List<HangPhong> hangPhongs = new java.util.ArrayList<>();
        for (String hId : hangPhongIdList) {
            HangPhong hp = hangPhongRepository.findById(hId)
                    .orElseThrow(() -> new CommonException("Hạng phòng không tồn tại: " + hId));
            hangPhongs.add(hp);
            BigDecimal giaDem = hp.getBasePrice() != null ? hp.getBasePrice() : BigDecimal.ZERO;
            // [BR-BIZ-40] Tiền phòng mỗi đêm khách phải trả đã gồm % VAT: giá_cơ_bản * (1 + vatRate / 100)
            BigDecimal vatRate = hp.getVatRate() != null ? hp.getVatRate() : new BigDecimal("8.00");
            BigDecimal vatMultiplier = BigDecimal.ONE.add(vatRate.divide(new BigDecimal("100"), 4, java.math.RoundingMode.HALF_UP));
            BigDecimal giaDemCoThue = giaDem.multiply(vatMultiplier).setScale(0, java.math.RoundingMode.HALF_UP);
            grandTotal = grandTotal.add(giaDemCoThue.multiply(BigDecimal.valueOf(nights)));
        }

        // [BR-BIZ-12] Giữ phòng NGAY khi tạo đơn theo số lượng từng hạng (chống đặt trùng): hết
        // phòng ở bất kỳ đêm nào -> lỗi CONFLICT, transaction rollback toàn bộ.
        // Đơn chờ thanh toán quá hạn / khách bỏ đơn -> huyDoQuaHanThanhToan trả lại
        // phòng.
        Map<String, Long> demandMap = hangPhongIdList.stream()
                .collect(Collectors.groupingBy(Function.identity(), Collectors.counting()));
        for (Map.Entry<String, Long> entry : demandMap.entrySet()) {
            giuPhong(entry.getKey(), request.getCheckInDate(), request.getCheckOutDate(), entry.getValue().intValue());
        }

        DatPhong datPhong = DatPhong.builder()
                .bookingCode(generateBookingCode())
                .nguoiDung(nguoiDung)
                .contactName(request.getContactName())
                .contactEmail(request.getContactEmail() != null ? request.getContactEmail().trim() : null)
                .contactPhone(request.getContactPhone())
                // BR-LEGAL-01: không ghi id_number_raw, chỉ lưu ciphertext + hash
                .idNumberEncrypted(idNumber != null ? cryptoService.encryptString(idNumber) : null)
                .idNumberHash(idNumber != null ? cryptoService.idNumberHash(idNumber) : null)
                .checkInDate(request.getCheckInDate())
                .checkOutDate(request.getCheckOutDate())
                .numAdults(request.getNumAdults())
                .numChildren(request.getNumChildren())
                .status(BookingStatus.PENDING)
                // PAY-01: không cọc. deposit_amount = số tiền ĐÃ TRẢ TRƯỚC, cập nhật khi nhận
                // đủ tiền
                .depositAmount(BigDecimal.ZERO)
                .estimatedTotal(grandTotal)
                .specialRequest(request.getSpecialRequest())
                .build();

        DatPhong savedDatPhong = datPhongRepository.save(datPhong);

        ChiTietDatPhong firstChiTiet = null;
        for (HangPhong hp : hangPhongs) {
            BigDecimal giaDem = hp.getBasePrice() != null ? hp.getBasePrice() : BigDecimal.ZERO;
            ChiTietDatPhong chiTiet = ChiTietDatPhong.builder()
                    .datPhong(savedDatPhong)
                    .hangPhong(hp)
                    .ratePerNight(giaDem)
                    .build();
            chiTietDatPhongRepository.save(chiTiet);
            if (firstChiTiet == null) {
                firstChiTiet = chiTiet;
            }
        }

        if (idNumber != null) {
            if (donOnline) {
                // BR-LEGAL-05: ghi rõ căn cứ pháp lý = consent của chính khách
                auditLogService.log(AuditAction.IDENTITY_UPDATE, "DAT_PHONG", savedDatPhong.getId(),
                        "fields=[idNumber], source=booking, legalBasis=CONSENT, consentId=" + (consent != null ? consent.getId() : "null"));
            } else {
                // Đặt phòng tại quầy (Walk-in): Lễ tân thu thập CCCD làm thủ tục nhận phòng theo Luật Cư trú
                auditLogService.log(AuditAction.IDENTITY_UPDATE, "DAT_PHONG", savedDatPhong.getId(),
                        "fields=[idNumber], source=counter_walkin, legalBasis=LUAT_CU_TRU");
            }
        }

        DatPhongResponse response = toDatPhongResponse(savedDatPhong, firstChiTiet);
        if (donOnline) {
            ThanhToan thanhToan = thanhToanFactory.taoHoacLayChoDatPhong(savedDatPhong);
            response.setPayment(thanhToanFactory.toResponse(thanhToan));
        }
        return response;
    }

    @Override
    @Transactional
    public DatPhongResponse xacNhanThanhToanTaiQuay(String datPhongId, PaymentMethod method) {
        if (method != PaymentMethod.CASH && method != PaymentMethod.CARD) {
            throw new CommonException("Thanh toán tại quầy chỉ nhận tiền mặt (CASH) hoặc thẻ (CARD)");
        }
        DatPhong datPhong = datPhongRepository.findById(datPhongId)
                .orElseThrow(() -> new CommonException("Không tìm thấy đơn đặt phòng: " + datPhongId));
        if (datPhong.getStatus() != BookingStatus.PENDING) {
            throw new CommonException("Chỉ xác nhận thanh toán cho đơn đang chờ thanh toán");
        }
        // PAY-02: đơn chỉ CONFIRMED khi có bản ghi thanh toán SUCCEEDED đủ 100%
        ThanhToan thanhToan = thanhToanFactory.ghiNhanThuTaiQuay(datPhong, method);
        // [PAY-07] Huỷ mọi session QR SePay cũ đang INITIATED của đơn để tránh hiển thị popup thanh toán rác
        thanhToanRepository.cancelPendingPaymentsOfBooking(datPhong.getId());
        datPhong.setDepositAmount(thanhToan.getAmount());
        datPhong.setStatus(BookingStatus.CONFIRMED);
        DatPhong updated = datPhongRepository.save(datPhong);
        auditLogService.log(AuditAction.PAYMENT_COUNTER_CONFIRMED, "DAT_PHONG", updated.getId(), "method=" + method);
        bookingEmailService.guiEmailDatPhongThanhCong(updated);
        ChiTietDatPhong ct = updated.getDetails().isEmpty() ? null : updated.getDetails().get(0);
        return toDatPhongResponse(updated, ct);
    }

    @Override
    @Transactional(readOnly = true)
    public List<DatPhongResponse> layDanhSachDatPhongCuaToi(String username) {
        NguoiDung user = nguoiDungRepository.findByEmail(username)
                .orElseThrow(() -> new CommonException("Người dùng không tồn tại"));

        List<DatPhong> list = datPhongRepository.findByNguoiDung_IdOrderByCreatedAtDesc(user.getId());
        return list.stream().map(dp -> {
            ChiTietDatPhong ct = dp.getDetails().isEmpty() ? null : dp.getDetails().get(0);
            return toDatPhongResponse(dp, ct);
        }).toList();
    }

    /**
     * @trace UC08, UC09 | Lễ tân/Quản lý xem danh sách đặt phòng có phân trang và tìm kiếm
     */
    @Override
    @Transactional(readOnly = true)
    public BaseResponsePaging<DatPhongResponse> layTatCaDatPhongAdmin(int page, int size, String search, String status) {
        BookingStatus statusFilter = StringUtils.isBlank(status) || "ALL".equalsIgnoreCase(status.trim())
                ? null : parseBookingStatus(status);
        String keywordPattern = StringUtils.isBlank(search)
                ? null : "%" + QueryUtils.escapeLike(search.trim().toLowerCase(Locale.ROOT)) + "%";

        Specification<DatPhong> specification = (root, query, criteriaBuilder) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (statusFilter != null) predicates.add(criteriaBuilder.equal(root.get("status"), statusFilter));
            if (keywordPattern != null) {
                predicates.add(criteriaBuilder.or(
                        criteriaBuilder.like(criteriaBuilder.lower(root.get("bookingCode")), keywordPattern, '\\'),
                        criteriaBuilder.like(criteriaBuilder.lower(root.get("contactName")), keywordPattern, '\\'),
                        criteriaBuilder.like(root.get("contactPhone"), keywordPattern, '\\')));
            }
            return criteriaBuilder.and(predicates.toArray(new Predicate[0]));
        };

        int safePage = Math.max(page, 0);
        int safeSize = Math.min(Math.max(size, 1), 100);
        // Thêm id làm khóa phụ: nhiều đơn trùng createdAt vẫn có thứ tự ổn định -> không trùng/sót khi chuyển trang
        Pageable pageable = PageRequest.of(safePage, safeSize,
                Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("id")));

        Page<DatPhong> pageResult = datPhongRepository.findAll(specification, pageable);
        // Nạp chi tiết/hạng phòng/phòng của cả trang bằng 1 query (@EntityGraph), giữ đúng thứ tự trang
        List<String> pageIds = pageResult.getContent().stream().map(DatPhong::getId).toList();
        Map<String, DatPhong> datPhongById = datPhongRepository.findByIdIn(pageIds).stream()
                .collect(Collectors.toMap(DatPhong::getId, Function.identity()));
        List<DatPhongResponse> items = pageIds.stream().map(datPhongById::get).map(datPhong -> {
            ChiTietDatPhong firstChiTiet = datPhong.getDetails().isEmpty() ? null : datPhong.getDetails().get(0);
            return toDatPhongResponse(datPhong, firstChiTiet);
        }).toList();

        return BaseResponsePaging.<DatPhongResponse>builder()
                .data(items)
                .page(pageResult.getNumber())
                .size(pageResult.getSize())
                .total(pageResult.getTotalElements())
                .build();
    }

    private static BookingStatus parseBookingStatus(String status) {
        try {
            return BookingStatus.valueOf(status.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException exception) {
            throw new CommonException(HttpStatus.BAD_REQUEST, "Trạng thái đặt phòng không hợp lệ");
        }
    }

    @Override
    @Transactional(readOnly = true)
    public DatPhongResponse layChiTietDatPhong(String id) {
        DatPhong datPhong = datPhongRepository.findById(id)
                .orElseThrow(() -> new CommonException("Không tìm thấy đơn đặt phòng: " + id));
        // W1-M4 (BR-LEGAL-06): chỉ chủ đơn hoặc RECEPTIONIST/MANAGER/ADMIN
        assertOwnerOrStaff(datPhong);
        if (!isOwner(datPhong) && hasIdNumber(datPhong)) {
            // BR-LEGAL-05: nhân viên xem đơn có số giấy tờ
            auditLogService.log(AuditAction.IDENTITY_VIEW, "DAT_PHONG", datPhong.getId(), "source=booking-detail");
        }

        ChiTietDatPhong ct = datPhong.getDetails().isEmpty() ? null : datPhong.getDetails().get(0);
        return toDatPhongResponse(datPhong, ct);
    }

    @Override
    @Transactional
    public DatPhongResponse checkInLuuTru(String datPhongId, CheckInRequest request) {
        DatPhong datPhong = datPhongRepository.findById(datPhongId)
                .orElseThrow(() -> new CommonException("Không tìm thấy đơn đặt phòng: " + datPhongId));

        // [BR-BIZ-10] Quy tắc nghiệp vụ nhận phòng: Chỉ được làm thủ tục Check-in từ ngày khách đăng ký nhận phòng
        LocalDate today = LocalDate.now(ZoneId.of("Asia/Ho_Chi_Minh"));
        if (today.isBefore(datPhong.getCheckInDate())) {
            throw new CommonException("Chưa đến ngày nhận phòng (" + datPhong.getCheckInDate() + "). Chỉ có thể làm thủ tục Check-in từ ngày nhận phòng!");
        }
        if (datPhong.getStatus() == BookingStatus.CANCELLED || datPhong.getStatus() == BookingStatus.NO_SHOW || datPhong.getStatus() == BookingStatus.CHECKED_OUT) {
            throw new CommonException("Không thể làm thủ tục Check-in cho đơn đặt phòng ở trạng thái " + datPhong.getStatus());
        }
        if (datPhong.getStatus() == BookingStatus.CHECKED_IN) {
            throw new CommonException("Đơn đã check-in. Bổ sung khách lưu trú tại trang Khai báo lưu trú");
        }

        // Đối chiếu CCCD/Hộ chiếu người đặt (kiểm tra TRƯỚC khi gán phòng):
        // - Đơn chưa có số (đặt online) -> bắt buộc nhập, lưu mới.
        // - Đơn đã có số (đặt tại quầy / khách tự khai) mà số nhập lúc check-in KHÁC -> 409, trừ khi lễ tân
        //   đã xác nhận đổi (xacNhanDoiCccd = true) sau khi kiểm tra giấy tờ thật.
        String contactIdNumber = request.getContactIdNumber() != null && !request.getContactIdNumber().isBlank()
                ? CryptoService.normalizeIdNumber(request.getContactIdNumber().trim())
                : null;
        if (contactIdNumber != null) {
            String loi = GiayToUtils.loiDinhDang(request.getContactIdType(), contactIdNumber, "của người đặt phòng");
            if (loi != null) throw new CommonException(loi);
        }
        if (!hasIdNumber(datPhong)) {
            if (contactIdNumber == null) {
                throw new CommonException(
                        "Đơn đặt phòng chưa có số CCCD/Hộ chiếu của người đặt, vui lòng nhập trước khi check-in");
            }
            luuSoGiayTo(datPhong, contactIdNumber, "source=check-in");
        } else if (contactIdNumber != null && !khopSoGiayTo(datPhong, contactIdNumber)) {
            if (!Boolean.TRUE.equals(request.getXacNhanDoiCccd())) {
                throw new CommonException(HttpStatus.CONFLICT, thongBaoKhongKhop(datPhong, contactIdNumber));
            }
            luuSoGiayTo(datPhong, contactIdNumber, "source=check-in, reason=khong-khop-le-tan-xac-nhan");
        }

        List<ChiTietDatPhong> existingDetails = datPhong.getDetails();
        List<ChiTietDatPhong> processedDetails = new ArrayList<>();

        if (request.getDanhSachPhongGan() != null && !request.getDanhSachPhongGan().isEmpty()) {
            List<ChiTietPhongGanDto> items = request.getDanhSachPhongGan();
            for (int i = 0; i < items.size(); i++) {
                ChiTietPhongGanDto item = items.get(i);
                if (item.getPhongId() == null)
                    continue;

                Phong phong = phongRepository.findById(item.getPhongId())
                        .orElseThrow(() -> new CommonException("Không tìm thấy phòng"));

                ChiTietDatPhong chiTiet = null;
                if (item.getChiTietDatPhongId() != null) {
                    chiTiet = chiTietDatPhongRepository.findById(item.getChiTietDatPhongId()).orElse(null);
                }
                if (chiTiet == null && i < existingDetails.size()) {
                    chiTiet = existingDetails.get(i);
                }

                if (chiTiet == null) {
                    chiTiet = ChiTietDatPhong.builder()
                            .datPhong(datPhong)
                            .hangPhong(phong.getHangPhong())
                            .ratePerNight(phong.getHangPhong() != null && phong.getHangPhong().getBasePrice() != null
                                    ? phong.getHangPhong().getBasePrice()
                                    : BigDecimal.ZERO)
                            .build();
                } else if (chiTiet.getHangPhong() != null
                        && !phong.getHangPhong().getId().equals(chiTiet.getHangPhong().getId())) {
                    throw new CommonException(
                            "Phòng được chọn (" + phong.getRoomNumber() + ") không thuộc Hạng phòng đã đặt ("
                                    + chiTiet.getHangPhong().getName() + ")");
                }
                assertPhongCoTheGan(phong, chiTiet);

                chiTiet.setPhong(phong);
                chiTietDatPhongRepository.save(chiTiet);

                phong.setOccupancyStatus(OccupancyStatus.OCCUPIED);
                phongRepository.save(phong);
                processedDetails.add(chiTiet);
            }

            // Dọn dẹp chi tiết dư thừa nếu trước đó bị tạo lặp
            if (existingDetails.size() > items.size()) {
                List<ChiTietDatPhong> toRemove = new ArrayList<>(
                        existingDetails.subList(items.size(), existingDetails.size()));
                for (ChiTietDatPhong removed : toRemove) {
                    existingDetails.remove(removed);
                    if (removed.getPhong() != null) {
                        Phong p = removed.getPhong();
                        p.setOccupancyStatus(OccupancyStatus.VACANT);
                        phongRepository.save(p);
                    }
                    chiTietDatPhongRepository.delete(removed);
                }
            }
        } else if (request.getChiTietDatPhongId() != null && request.getPhongId() != null) {
            ChiTietDatPhong chiTiet = chiTietDatPhongRepository.findById(request.getChiTietDatPhongId())
                    .orElseThrow(() -> new CommonException("Không tìm thấy chi tiết đặt phòng"));
            Phong phong = phongRepository.findById(request.getPhongId())
                    .orElseThrow(() -> new CommonException("Không tìm thấy phòng: " + request.getPhongId()));

            if (!phong.getHangPhong().getId().equals(chiTiet.getHangPhong().getId())) {
                throw new CommonException(
                        "Phòng được chọn (" + phong.getRoomNumber() + ") không thuộc Hạng phòng đã đặt ("
                                + chiTiet.getHangPhong().getName() + ")");
            }
            assertPhongCoTheGan(phong, chiTiet);

            chiTiet.setPhong(phong);
            chiTietDatPhongRepository.save(chiTiet);

            phong.setOccupancyStatus(OccupancyStatus.OCCUPIED);
            phongRepository.save(phong);
            processedDetails.add(chiTiet);
        } else {
            throw new CommonException("Vui lòng chọn số phòng thực tế để gán cho khách");
        }

        ChiTietDatPhong primaryChiTiet = processedDetails.isEmpty() ? null : processedDetails.get(0);

        // Khai báo lưu trú theo Luật Cư trú Đ.30 — bắt buộc đủ thông tin, mỗi khách gắn đúng phòng (BR-LEGAL-11..14)
        khaiBaoLuuTruService.luuKhaiBaoKhiCheckIn(datPhong, processedDetails, request.getDanhSachKhach());

        // Ghi nhận thời điểm & người làm thủ tục nhận phòng (mốc tính hạn thông báo lưu trú)
        LocalDateTime thoiDiemNhanPhong = LocalDateTime.now(ZoneId.of("Asia/Ho_Chi_Minh"));
        NguoiDung leTan = SecurityUtils.currentUserId().flatMap(nguoiDungRepository::findById).orElse(null);
        for (ChiTietDatPhong ct : processedDetails) {
            if (ct.getActualCheckIn() == null) {
                ct.setActualCheckIn(thoiDiemNhanPhong);
                ct.setCheckedInBy(leTan);
                chiTietDatPhongRepository.save(ct);
            }
        }

        // Đổi trạng thái đơn sang CHECKED_IN
        datPhong.setStatus(BookingStatus.CHECKED_IN);
        DatPhong updated = datPhongRepository.save(datPhong);

        // TỰ ĐỘNG SINH HÓA ĐƠN FOLIO LƯU TRÚ CHO KHÁCH HÀNG NGHỈ DƯỠNG KHI CHECK-IN
        // PHÒNG
        try {
            folioService.autoCreateFolioForCheckedInBooking(updated);
        } catch (Exception ignored) {
            // Đảm bảo không làm gãy luồng check-in nếu có xung đột nhẹ
        }

        return toDatPhongResponse(updated, primaryChiTiet);
    }

    @Override
    @Transactional
    public DatPhongResponse doiPhongLuuTru(String datPhongId, String phongMoiId) {
        DatPhong datPhong = datPhongRepository.findById(datPhongId)
                .orElseThrow(() -> new CommonException("Không tìm thấy đơn đặt phòng: " + datPhongId));

        if (datPhong.getStatus() != BookingStatus.CHECKED_IN) {
            throw new CommonException("Chỉ có thể đổi phòng khi đơn đang ở trạng thái CHECKED_IN");
        }

        ChiTietDatPhong chiTiet = datPhong.getDetails().isEmpty() ? null : datPhong.getDetails().get(0);
        if (chiTiet == null) {
            throw new CommonException("Đơn đặt phòng chưa có chi tiết");
        }

        Phong phongMoi = phongRepository.findById(phongMoiId)
                .orElseThrow(() -> new CommonException("Không tìm thấy phòng mới: " + phongMoiId));

        if (!phongMoi.getHangPhong().getId().equals(chiTiet.getHangPhong().getId())) {
            throw new CommonException("Phòng mới phải cùng Hạng phòng với hạng phòng khách đã đặt");
        }
        assertPhongCoTheGan(phongMoi, chiTiet);

        // Trả phòng cũ về VACANT
        Phong phongCu = chiTiet.getPhong();
        if (phongCu != null) {
            phongCu.setOccupancyStatus(OccupancyStatus.VACANT);
            phongRepository.save(phongCu);
        }

        // Gán phòng mới & chuyển OCCUPIED
        phongMoi.setOccupancyStatus(OccupancyStatus.OCCUPIED);
        phongRepository.save(phongMoi);

        chiTiet.setPhong(phongMoi);
        chiTietDatPhongRepository.save(chiTiet);

        return toDatPhongResponse(datPhong, chiTiet);
    }

    @Override
    @Transactional
    public DatPhongResponse checkOutLuuTru(String datPhongId) {
        DatPhong datPhong = datPhongRepository.findById(datPhongId)
                .orElseThrow(() -> new CommonException("Không tìm thấy đơn đặt phòng: " + datPhongId));
        assertOwnerOrStaff(datPhong); // W1-C1 (check-out-guest)

        if (datPhong.getStatus() != BookingStatus.CHECKED_IN) {
            throw new CommonException("Chỉ có thể Check-out khi khách đang ở trạng thái CHECKED_IN");
        }

        // [BR-BIZ-19] Còn nợ Folio thì không cho check-out, tránh thất thoát doanh thu
        try {
            FolioResponse folio = folioService.layChiTietFolioTheoBookingId(datPhongId);
            if (folio != null && folio.getBalance() != null && folio.getBalance().compareTo(BigDecimal.ZERO) > 0) {
                String formattedBalance = String.format("%,d", folio.getBalance().longValue()).replace(',', '.');
                throw new CommonException(HttpStatus.BAD_REQUEST, "Không thể hoàn tất Check-out: Khách hàng vẫn còn dư nợ "
                        + formattedBalance + " VNĐ trên Sổ Folio #"
                        + folio.getFolioNumber() + ". Vui lòng quyết toán chi phí trước khi làm thủ tục trả phòng!");
            }
            // Dư nợ = 0 vẫn phải quyết toán (đóng Folio) trước — không để Folio OPEN sau khi khách đã trả phòng
            if (folio != null && folio.getStatus() == OpenClosedStatus.OPEN) {
                throw new CommonException(HttpStatus.BAD_REQUEST, "Không thể hoàn tất Check-out: Sổ Folio #"
                        + folio.getFolioNumber() + " chưa được quyết toán. Vui lòng kiểm tra dư nợ và quyết toán Folio "
                        + "trước khi làm thủ tục trả phòng!");
            }
        } catch (CommonException e) {
            throw e;
        }




        // Trả MỌI phòng của đơn: phòng trống nhưng cần dọn (DIRTY) — lễ tân chuyển lại CLEAN / INSPECTED thủ công
        LocalDateTime thoiDiemTraPhong = LocalDateTime.now(ZoneId.of("Asia/Ho_Chi_Minh"));
        NguoiDung nguoiThucHien = SecurityUtils.currentUserId().flatMap(nguoiDungRepository::findById).orElse(null);
        for (ChiTietDatPhong chiTietPhong : datPhong.getDetails()) {
            Phong phong = chiTietPhong.getPhong();
            if (phong != null) {
                phong.setOccupancyStatus(OccupancyStatus.VACANT);
                phong.setHousekeepingStatus(HousekeepingStatus.DIRTY);
                phongRepository.save(phong);
            }
            if (chiTietPhong.getActualCheckOut() == null) {
                chiTietPhong.setActualCheckOut(thoiDiemTraPhong);
                chiTietPhong.setCheckedOutBy(nguoiThucHien);
                chiTietDatPhongRepository.save(chiTietPhong);
            }
        }
        ChiTietDatPhong chiTiet = datPhong.getDetails().isEmpty() ? null : datPhong.getDetails().get(0);

        datPhong.setStatus(BookingStatus.CHECKED_OUT);
        DatPhong updated = datPhongRepository.save(datPhong);

        return toDatPhongResponse(updated, chiTiet);
    }

    @Override
    @Transactional
    public DatPhongResponse danhDauNoShow(String datPhongId) {
        DatPhong datPhong = datPhongRepository.findById(datPhongId)
                .orElseThrow(() -> new CommonException("Không tìm thấy đơn đặt phòng: " + datPhongId));

        if (datPhong.getStatus() != BookingStatus.CONFIRMED && datPhong.getStatus() != BookingStatus.PENDING) {
            throw new CommonException("Chỉ có thể đánh dấu NO_SHOW cho đơn đang ở trạng thái PENDING hoặc CONFIRMED");
        }

        datPhong.setStatus(BookingStatus.NO_SHOW);
        DatPhong updated = datPhongRepository.save(datPhong);

        ChiTietDatPhong ct = updated.getDetails().isEmpty() ? null : updated.getDetails().get(0);
        // Khách không đến: trả lại phòng từ hôm nay để bán lại (tiền đã trả không hoàn
        // — PAY-01)
        LocalDate from = datPhong.getCheckInDate().isAfter(LocalDate.now()) ? datPhong.getCheckInDate()
                : LocalDate.now();
        traPhong(updated, from, datPhong.getCheckOutDate());
        return toDatPhongResponse(updated, ct);
    }

    @Override
    @Transactional
    public DatPhongResponse suaDatPhongPending(String datPhongId, DatPhongCreateRequest request) {
        DatPhong datPhong = datPhongRepository.findById(datPhongId)
                .orElseThrow(() -> new CommonException("Không tìm thấy đơn đặt phòng: " + datPhongId));
        assertOwnerOrStaff(datPhong); // W1-C1

        if (datPhong.getStatus() != BookingStatus.PENDING) {
            throw new CommonException("Chỉ được chỉnh sửa đơn khi đang ở trạng thái PENDING");
        }
        // Đơn chờ thanh toán đã có mã QR với số tiền cố định -> không đổi ngày tại chỗ.
        // Muốn đổi ngày: bỏ đơn chưa thanh toán (trả phòng ngay) rồi đặt lại.
        if (!request.getCheckInDate().equals(datPhong.getCheckInDate())
                || !request.getCheckOutDate().equals(datPhong.getCheckOutDate())) {
            throw new CommonException(
                    "Không thể đổi ngày của đơn chờ thanh toán. Vui lòng bỏ đơn này và đặt lại với ngày mới.");
        }

        datPhong.setContactName(request.getContactName());
        datPhong.setContactEmail(request.getContactEmail());
        datPhong.setContactPhone(request.getContactPhone());
        datPhong.setNumAdults(request.getNumAdults());
        datPhong.setNumChildren(request.getNumChildren());
        datPhong.setSpecialRequest(request.getSpecialRequest());

        DatPhong updated = datPhongRepository.save(datPhong);
        ChiTietDatPhong ct = updated.getDetails().isEmpty() ? null : updated.getDetails().get(0);
        return toDatPhongResponse(updated, ct);
    }

    @Override
    @Transactional
    public DatPhongResponse capNhatDatPhongAdmin(String datPhongId, DatPhongCreateRequest request) {
        DatPhong datPhong = datPhongRepository.findById(datPhongId)
                .orElseThrow(() -> new CommonException("Không tìm thấy đơn đặt phòng: " + datPhongId));

        if (datPhong.getStatus() == BookingStatus.CANCELLED || datPhong.getStatus() == BookingStatus.CHECKED_OUT
                || datPhong.getStatus() == BookingStatus.NO_SHOW) {
            throw new CommonException("Không thể chỉnh sửa đơn đã hủy, đã check-out hoặc no-show");
        }

        datPhong.setContactName(request.getContactName());
        datPhong.setContactEmail(request.getContactEmail());
        datPhong.setContactPhone(request.getContactPhone());
        if (request.getIdNumber() != null && !request.getIdNumber().isBlank()) {
            String norm = CryptoService.normalizeIdNumber(request.getIdNumber().trim());
            String loiGiayTo = GiayToUtils.loiDinhDang(request.getIdType(), norm, null);
            if (loiGiayTo != null) throw new CommonException(loiGiayTo);
            luuSoGiayTo(datPhong, norm, "source=admin-update");
        }
        // Đổi ngày lưu trú: trả phòng khoảng cũ, giữ phòng khoảng mới (hết phòng ->
        // 409, rollback)
        doiNgayGiuPhong(datPhong, request.getCheckInDate(), request.getCheckOutDate());
        datPhong.setCheckInDate(request.getCheckInDate());
        datPhong.setCheckOutDate(request.getCheckOutDate());
        datPhong.setNumAdults(request.getNumAdults());
        datPhong.setNumChildren(request.getNumChildren());
        datPhong.setSpecialRequest(request.getSpecialRequest());

        DatPhong updated = datPhongRepository.save(datPhong);
        ChiTietDatPhong ct = updated.getDetails().isEmpty() ? null : updated.getDetails().get(0);
        return toDatPhongResponse(updated, ct);
    }

    @Override
    @Transactional
    public void xacNhanDaThanhToan(String datPhongId, BigDecimal soTienDaTra) {
        DatPhong datPhong = datPhongRepository.findByIdAndStatus(datPhongId, BookingStatus.PENDING).orElse(null);
        if (datPhong == null)
            return; // đã xác nhận trước đó (idempotent)
        // PAY-01: PaymentConfirmer chỉ gọi khi đã nhận đủ số tiền trên QR -> đơn được
        // trả trước 100%.
        // Dùng estimatedTotal (không dùng soTienDaTra) để chế độ demo SEPAY_TEST_AMOUNT
        // không làm lệch folio / check-out.
        BigDecimal daTra = datPhong.getEstimatedTotal() != null ? datPhong.getEstimatedTotal() : soTienDaTra;
        datPhong.setDepositAmount(daTra);
        datPhong.setStatus(BookingStatus.CONFIRMED);
        datPhongRepository.save(datPhong);
        bookingEmailService.guiEmailDatPhongThanhCong(datPhong);
    }

    /**
     * PAY-03: chỉ hệ thống hủy đơn — khi quá hạn giữ chỗ mà chưa nhận đủ tiền.
     * Khách KHÔNG tự hủy đơn (dự án không hỗ trợ hủy / hoàn tiền).
     */
    @Override
    @Transactional
    public void huyDoQuaHanThanhToan(String datPhongId) {
        datPhongRepository.findByIdAndStatus(datPhongId, BookingStatus.PENDING).ifPresent(datPhong -> {
            datPhong.setStatus(BookingStatus.CANCELLED);
            datPhong.setCancelledAt(LocalDateTime.now());
            datPhongRepository.save(datPhong);
            // Trả lại toàn bộ phòng đã giữ lúc tạo đơn để khách khác đặt được
            traPhong(datPhong, datPhong.getCheckInDate(), datPhong.getCheckOutDate());
            for (ChiTietDatPhong ct : datPhong.getDetails()) {
                if (ct.getPhong() != null) {
                    Phong phong = ct.getPhong();
                    phong.setOccupancyStatus(OccupancyStatus.VACANT);
                    phongRepository.save(phong);
                }
            }
        });
    }

    /**
     * Giữ soLuong phòng của hạng cho mọi đêm [checkIn, checkOut); thiếu bất kỳ đêm nào ->
     * 409 (rollback cả transaction).
     */
    private void giuPhong(String hangPhongId, LocalDate checkIn, LocalDate checkOut, int soLuong) {
        long nights = ChronoUnit.DAYS.between(checkIn, checkOut);
        tonKhoPhongRepository.khoiTaoNeuThieu(hangPhongId, checkIn, checkOut);
        int giuDuoc = tonKhoPhongRepository.giuChoSoLuong(hangPhongId, checkIn, checkOut, soLuong);
        if (giuDuoc != nights) {
            String name = hangPhongRepository.findById(hangPhongId).map(HangPhong::getName).orElse(hangPhongId);
            throw new CommonException(HttpStatus.CONFLICT,
                    "Hạng phòng \"" + name + "\" không đủ " + soLuong
                            + " phòng trống cho một hoặc nhiều đêm trong khoảng ngày đã chọn. Vui lòng chọn ngày hoặc hạng phòng khác.");
        }
    }

    /**
     * [BR-BIZ-21, BR-BIZ-22] Chỉ gán khách vào phòng đang hoạt động và còn trống. Phòng đã gán cho chính chi tiết
     * này (check-in lại) thì bỏ qua kiểm tra trống.
     */
    private void assertPhongCoTheGan(Phong phong, ChiTietDatPhong chiTiet) {
        if (phong.getServiceStatus() != ServiceStatus.IN_SERVICE) {
            String lyDo = phong.getServiceStatus() == ServiceStatus.OUT_OF_ORDER ? "đang hỏng hóc" : "đã ngừng hoạt động";
            throw new CommonException("Phòng " + phong.getRoomNumber() + " " + lyDo + ", không thể xếp khách vào phòng này");
        }
        boolean daGanChoChiTietNay = chiTiet.getPhong() != null && chiTiet.getPhong().getId().equals(phong.getId());
        if (phong.getOccupancyStatus() == OccupancyStatus.OCCUPIED && !daGanChoChiTietNay) {
            throw new CommonException("Phòng " + phong.getRoomNumber() + " đang có khách, vui lòng chọn phòng khác");
        }
        // Phòng vừa trả (DIRTY) chưa dọn xong thì không xếp khách mới
        if (phong.getHousekeepingStatus() == HousekeepingStatus.DIRTY && !daGanChoChiTietNay) {
            throw new CommonException("Phòng " + phong.getRoomNumber() + " đang chờ dọn dẹp, vui lòng chọn phòng khác");
        }
    }

    /** Số phòng đơn đang giữ theo từng hạng — mỗi ChiTietDatPhong là 1 phòng đã trừ tồn kho lúc tạo đơn. */
    private Map<String, Long> demandTheoHangPhong(DatPhong datPhong) {
        return datPhong.getDetails().stream()
                .filter(chiTiet -> chiTiet.getHangPhong() != null)
                .collect(Collectors.groupingBy(chiTiet -> chiTiet.getHangPhong().getId(), Collectors.counting()));
    }

    /** Trả lại toàn bộ phòng đơn đang giữ cho các đêm [from, to). */
    private void traPhong(DatPhong datPhong, LocalDate from, LocalDate to) {
        demandTheoHangPhong(datPhong).forEach((hangPhongId, soLuong) ->
                tonKhoPhongRepository.traChoSoLuong(hangPhongId, from, to, soLuong.intValue()));
    }

    /**
     * Đổi ngày lưu trú: trả phòng của khoảng cũ, giữ phòng cho khoảng mới (trong
     * cùng transaction).
     */
    private void doiNgayGiuPhong(DatPhong datPhong, LocalDate newCheckIn, LocalDate newCheckOut) {
        Map<String, Long> demandMap = demandTheoHangPhong(datPhong);
        if (demandMap.isEmpty())
            return;
        if (newCheckIn.equals(datPhong.getCheckInDate()) && newCheckOut.equals(datPhong.getCheckOutDate()))
            return;
        if (!newCheckOut.isAfter(newCheckIn)) {
            throw new CommonException("Ngày trả phòng (Check-out) phải sau ngày nhận phòng (Check-in)");
        }
        traPhong(datPhong, datPhong.getCheckInDate(), datPhong.getCheckOutDate());
        demandMap.forEach((hangPhongId, soLuong) ->
                giuPhong(hangPhongId, newCheckIn, newCheckOut, soLuong.intValue()));
    }

    /**
     * PAY-12: chặn giữ phòng ảo — mỗi email / SĐT tối đa MAX_PENDING_PER_CONTACT
     * đơn chờ thanh toán.
     */
    private void assertPendingLimit(String email, String phone) {
        long pendingEmail = datPhongRepository.countByContactEmailIgnoreCaseAndStatus(email.trim(), BookingStatus.PENDING);
        long pendingPhone = (phone != null && !phone.isBlank())
                ? datPhongRepository.countByContactPhoneAndStatus(phone.trim(), BookingStatus.PENDING)
                : 0;
        long pending = Math.max(pendingEmail, pendingPhone);
        if (pending >= MAX_PENDING_PER_CONTACT) {
            throw new CommonException(HttpStatus.CONFLICT,
                    "Bạn đang có " + pending
                            + " đơn chờ thanh toán. Vui lòng hoàn tất thanh toán hoặc bỏ đơn cũ chưa thanh toán rồi đặt lại.");
        }
    }

    /**
     * BK-yyyyMMdd-XXXXXX (18 ký tự): ngẫu nhiên vì mã đơn + email dùng để tra cứu
     * (PAY-10).
     */
    private static String generateBookingCode() {
        String datePart = LocalDate.now().format(DateTimeFormatter.BASIC_ISO_DATE);
        String random = UUID.randomUUID().toString().replace("-", "").substring(0, 6).toUpperCase(Locale.ROOT);
        return "BK-" + datePart + "-" + random;
    }

    // ===================== W1-C1 / W1-M4: kiểm quyền trên đơn (chống IDOR)
    // =====================

    /**
     * Nhân viên được thao tác mọi đơn (BR-LEGAL-06). FNB_STAFF/TOUR_GUIDE không
     * thuộc nhóm này.
     */
    static final List<String> BOOKING_STAFF_AUTHORITIES = List.of("ROLE_RECEPTIONIST", "ROLE_MANAGER", "ROLE_ADMIN");

    /**
     * Chủ đơn (tài khoản đã đăng nhập = dat_phong.nguoi_dung_id) hoặc
     * RECEPTIONIST/MANAGER/ADMIN; ngược lại 403.
     * Đơn khách vãng lai (nguoiDung null) chỉ nhân viên thao tác được. UUID khó
     * đoán KHÔNG thay cho kiểm quyền.
     */
    private static void assertOwnerOrStaff(DatPhong dp) {
        if (isBookingStaff() || isOwner(dp))
            return;
        throw new CommonException(HttpStatus.FORBIDDEN, "Bạn không có quyền thao tác trên đơn đặt phòng này");
    }

    private static boolean isOwner(DatPhong dp) {
        String currentUserId = SecurityUtils.currentUserId().orElse(null);
        return currentUserId != null && dp.getNguoiDung() != null && currentUserId.equals(dp.getNguoiDung().getId());
    }

    /**
     * Đọc authority trực tiếp từ SecurityContext (không phụ thuộc kiểu principal).
     */
    private static boolean isBookingStaff() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        return auth != null && auth.isAuthenticated() && auth.getAuthorities().stream()
                .anyMatch(a -> BOOKING_STAFF_AUTHORITIES.contains(a.getAuthority()));
    }

    private DatPhongResponse toDatPhongResponse(DatPhong dp, ChiTietDatPhong ct) {
        String hangPhongId = ct != null && ct.getHangPhong() != null ? ct.getHangPhong().getId() : null;
        String hangPhongName = ct != null && ct.getHangPhong() != null ? ct.getHangPhong().getName() : null;
        String phongId = ct != null && ct.getPhong() != null ? ct.getPhong().getId() : null;
        String roomNumber = ct != null && ct.getPhong() != null ? ct.getPhong().getRoomNumber() : null;
        String chiTietId = ct != null ? ct.getId() : null;

        List<ChiTietDatPhong> details = dp.getDetails();
        List<ChiTietDatPhongResponse> detailDtos = null;

        if (details != null && !details.isEmpty()) {
            detailDtos = details.stream().map(d -> ChiTietDatPhongResponse.builder()
                    .id(d.getId())
                    .hangPhongId(d.getHangPhong() != null ? d.getHangPhong().getId() : null)
                    .hangPhongName(d.getHangPhong() != null ? d.getHangPhong().getName() : null)
                    .phongId(d.getPhong() != null ? d.getPhong().getId() : null)
                    .roomNumber(d.getPhong() != null ? d.getPhong().getRoomNumber() : null)
                    .ratePerNight(d.getRatePerNight())
                    .build()).toList();

            if (chiTietId == null) {
                chiTietId = details.get(0).getId();
            }
            if (hangPhongId == null && details.get(0).getHangPhong() != null) {
                hangPhongId = details.get(0).getHangPhong().getId();
            }

            java.util.Map<String, Long> nameCounts = details.stream()
                    .filter(d -> d.getHangPhong() != null && d.getHangPhong().getName() != null)
                    .collect(java.util.stream.Collectors.groupingBy(d -> d.getHangPhong().getName(),
                            java.util.LinkedHashMap::new, java.util.stream.Collectors.counting()));

            if (!nameCounts.isEmpty()) {
                hangPhongName = nameCounts.entrySet().stream()
                        .map(e -> e.getValue() > 1 ? e.getValue() + " x " + e.getKey() : e.getKey())
                        .collect(java.util.stream.Collectors.joining(", "));
            }

            List<String> assignedRooms = details.stream()
                    .filter(d -> d.getPhong() != null && d.getPhong().getRoomNumber() != null)
                    .map(d -> d.getPhong().getRoomNumber())
                    .collect(java.util.stream.Collectors.toList());

            if (!assignedRooms.isEmpty()) {
                phongId = details.get(0).getPhong() != null ? details.get(0).getPhong().getId() : null;
                roomNumber = String.join(", ", assignedRooms);
            }
        }

        String displayId = displayIdNumber(dp);

        return DatPhongResponse.builder()
                .id(dp.getId())
                .bookingCode(dp.getBookingCode())
                .contactName(dp.getContactName())
                .contactEmail(dp.getContactEmail())
                .contactPhone(dp.getContactPhone())
                .idNumberMasked(displayId)
                .checkInDate(dp.getCheckInDate())
                .checkOutDate(dp.getCheckOutDate())
                .numAdults(dp.getNumAdults())
                .numChildren(dp.getNumChildren())
                .status(dp.getStatus())
                .depositAmount(dp.getDepositAmount())
                .estimatedTotal(dp.getEstimatedTotal())
                .specialRequest(dp.getSpecialRequest())
                .createdAt(dp.getCreatedAt())
                .hangPhongId(hangPhongId)
                .hangPhongName(hangPhongName)
                .chiTietDatPhongId(chiTietId)
                .phongId(phongId)
                .roomNumber(roomNumber)
                .details(detailDtos)
                .build();
    }

    /**
     * BR-LEGAL-02 (W1-M6): số giấy tờ khi ĐẶT PHÒNG chỉ được nhận từ khách đã đăng
     * nhập (GUEST) có tích đồng ý.
     * - Chưa đăng nhập -> 400 (không có tài khoản để ghi consent timestamp + IP).
     * - Nhân viên đặt hộ -> 400: nhập tại thủ tục check-in (khai báo lưu trú — Luật
     * Cư trú, không dựa vào consent).
     * - Khách chưa tích đồng ý -> 422.
     */
    private static void assertIdNumberAllowedAtBooking(DatPhongCreateRequest request) {
        if (SecurityUtils.currentUser().isEmpty()) {
            throw new CommonException(HttpStatus.BAD_REQUEST,
                    "Vui lòng đăng nhập để lưu giấy tờ, hoặc xuất trình tại quầy khi nhận phòng");
        }
        if (!SecurityUtils.hasAnyRole("GUEST")) {
            throw new CommonException(HttpStatus.BAD_REQUEST,
                    "Nhân viên không nhập số giấy tờ khi đặt hộ; vui lòng nhập khi làm thủ tục nhận phòng (khai báo lưu trú)");
        }
        if (!Boolean.TRUE.equals(request.getConsentAccepted())) {
            throw new CommonException(HttpStatus.UNPROCESSABLE_ENTITY, HoSoKhachService.CONSENT_REQUIRED_MESSAGE);
        }
    }

    @Override
    @Transactional(readOnly = true)
    public KiemTraCccdResponse kiemTraCccdCheckIn(String datPhongId, KiemTraCccdRequest request) {
        DatPhong datPhong = datPhongRepository.findById(datPhongId)
                .orElseThrow(() -> new CommonException("Không tìm thấy đơn đặt phòng: " + datPhongId));
        String so = CryptoService.normalizeIdNumber(request.getIdNumber().trim());
        String loi = GiayToUtils.loiDinhDang(request.getIdType(), so, null);
        if (loi != null) throw new CommonException(loi);
        boolean daCo = hasIdNumber(datPhong);
        boolean khop = !daCo || khopSoGiayTo(datPhong, so);
        String soDaLuu = daCo ? soDaLuuDaChe(datPhong) : null;
        return KiemTraCccdResponse.builder()
                .daCoSoGiayTo(daCo)
                .khop(khop)
                .soDaLuuMasked(soDaLuu)
                .soMoiMasked(CryptoService.mask(so))
                .thongBao(khop ? null : thongBaoKhongKhop(datPhong, so))
                .build();
    }

    /** BR-LEGAL-01: lưu số giấy tờ của đơn — mã hóa + hash, không giữ plaintext; ghi audit (không ghi số). */
    private void luuSoGiayTo(DatPhong datPhong, String normalized, String auditDetail) {
        datPhong.setIdNumberEncrypted(cryptoService.encryptString(normalized));
        datPhong.setIdNumberHash(cryptoService.idNumberHash(normalized));
        datPhong.setIdNumberRaw(null);
        auditLogService.log(AuditAction.IDENTITY_UPDATE, "DAT_PHONG", datPhong.getId(),
                "fields=[idNumber], " + auditDetail + ", legalBasis=LUAT_CU_TRU");
    }

    /** So khớp số giấy tờ (đã chuẩn hóa) với số lưu trên đơn: ưu tiên so HMAC, dữ liệu cũ thì giải mã so trực tiếp. */
    private boolean khopSoGiayTo(DatPhong dp, String normalized) {
        if (dp.getIdNumberHash() != null && !dp.getIdNumberHash().isBlank()) {
            return dp.getIdNumberHash().equals(cryptoService.idNumberHash(normalized));
        }
        String plain = giaiMaSoGiayTo(dp);
        return plain != null && normalized.equals(CryptoService.normalizeIdNumber(plain));
    }

    private String giaiMaSoGiayTo(DatPhong dp) {
        if (dp.getIdNumberEncrypted() != null) {
            try {
                return cryptoService.decryptToString(dp.getIdNumberEncrypted());
            } catch (IllegalStateException e) {
                log.error("Không giải mã được số giấy tờ của đơn {}", dp.getId());
                return null;
            }
        }
        return dp.getIdNumberRaw() != null && !dp.getIdNumberRaw().isBlank() ? dp.getIdNumberRaw() : null;
    }

    /** BR-LEGAL-06: chỉ Lễ tân/Admin thấy bản che ****1234 của số đã lưu; vai trò khác chỉ thấy ****. */
    private String soDaLuuDaChe(DatPhong dp) {
        if (!SecurityUtils.hasAnyRole("RECEPTIONIST", "ADMIN")) return "****";
        return CryptoService.mask(giaiMaSoGiayTo(dp));
    }

    /** Thông báo chỉ chứa số đã che (BR-LEGAL-06). */
    private String thongBaoKhongKhop(DatPhong dp, String normalized) {
        String cu = soDaLuuDaChe(dp);
        return "Số CCCD/Hộ chiếu vừa nhập (" + CryptoService.mask(normalized) + ") KHÔNG khớp với số đã lưu khi đặt phòng ("
                + (cu != null ? cu : "****") + "). Vui lòng kiểm tra lại giấy tờ của khách";
    }

    /** Đơn đã có số giấy tờ (dạng mã hóa mới hoặc dữ liệu cũ chưa migrate). */
    private static boolean hasIdNumber(DatPhong dp) {
        return dp.getIdNumberEncrypted() != null
                || (dp.getIdNumberRaw() != null && !dp.getIdNumberRaw().isBlank());
    }

    /**
     * BR-LEGAL-06: chủ đơn (GUEST đã đăng nhập) thấy đầy đủ; RECEPTIONIST/ADMIN chỉ
     * thấy bản che ****1234;
     * mọi vai trò khác (MANAGER, FNB_STAFF, TOUR_GUIDE, ẩn danh) nhận null. Giải mã
     * chỉ trong bộ nhớ.
     */
    private String displayIdNumber(DatPhong dp) {
        boolean owner = isBookingOwner(dp);
        // BR-LEGAL-06 (review wave 2 m4): ngoài chủ đơn chỉ Lễ tân/Admin thấy bản che;
        // MANAGER, FNB_STAFF,
        // TOUR_GUIDE... nhận null (không giải mã luôn).
        if (!owner && !SecurityUtils.hasAnyRole("RECEPTIONIST", "ADMIN")) {
            return null;
        }
        String plain;
        if (dp.getIdNumberEncrypted() != null) {
            try {
                plain = cryptoService.decryptToString(dp.getIdNumberEncrypted());
            } catch (IllegalStateException e) {
                log.error("Không giải mã được số giấy tờ của đơn {}", dp.getId());
                return "****";
            }
        } else if (dp.getIdNumberRaw() != null && !dp.getIdNumberRaw().isBlank()) {
            // Dữ liệu cũ chưa được LegacyIdNumberMigrator xử lý — vẫn hiển thị (che) để
            // không vỡ dữ liệu
            plain = dp.getIdNumberRaw();
        } else {
            return null;
        }
        return owner ? plain : CryptoService.mask(plain);
    }

    private static boolean isBookingOwner(DatPhong dp) {
        String currentUserId = SecurityUtils.currentUserId().orElse(null);
        // Chỉ tài khoản khách (GUEST) — nhân viên tự đặt hộ không được xem đầy đủ
        return currentUserId != null && dp.getNguoiDung() != null
                && currentUserId.equals(dp.getNguoiDung().getId())
                && SecurityUtils.hasAnyRole("GUEST");
    }
}
