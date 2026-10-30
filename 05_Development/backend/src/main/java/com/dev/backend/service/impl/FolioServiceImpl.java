package com.dev.backend.service.impl;

import com.dev.backend.constant.enums.Direction;
import com.dev.backend.constant.enums.OpenClosedStatus;
import com.dev.backend.constant.enums.SourceRefType;
import com.dev.backend.constant.enums.TransactionType;
import com.dev.backend.dto.request.FolioPostChargeRequest;
import com.dev.backend.dto.response.FolioResponse;
import com.dev.backend.dto.response.FolioTransactionResponse;
import com.dev.backend.entity.ChiTietDatPhong;
import com.dev.backend.entity.DatPhong;
import com.dev.backend.entity.GiaoDichSoKhach;
import com.dev.backend.entity.NguoiDung;
import com.dev.backend.entity.SoKhach;
import com.dev.backend.exception.customize.CommonException;
import com.dev.backend.repository.DatPhongRepository;
import com.dev.backend.repository.GiaoDichSoKhachRepository;
import com.dev.backend.repository.NguoiDungRepository;
import com.dev.backend.repository.SoKhachRepository;
import com.dev.backend.service.FolioService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class FolioServiceImpl implements FolioService {

    private final SoKhachRepository soKhachRepository;
    private final GiaoDichSoKhachRepository giaoDichSoKhachRepository;
    private final DatPhongRepository datPhongRepository;
    private final NguoiDungRepository nguoiDungRepository;

    @Override
    @Transactional
    public FolioResponse autoCreateFolioForCheckedInBooking(DatPhong datPhong) {
        if (datPhong == null) return null;

        // Kiểm tra xem đã có Folio cho đơn này chưa (kể cả OPEN hay CLOSED)
        SoKhach existing = soKhachRepository.findByDatPhong_Id(datPhong.getId())
                .orElse(null);
        if (existing != null) {
            return toFolioResponse(existing);
        }

        // Tạo Folio số dư mới: đổi tiền tố BK- thành FO- để đảm bảo không vượt quá 20 ký tự (VARCHAR(20))
        String bookingCode = datPhong.getBookingCode();
        String folioNum;
        if (bookingCode != null && bookingCode.startsWith("BK-")) {
            folioNum = "FO-" + bookingCode.substring(3);
        } else if (bookingCode != null && !bookingCode.isBlank()) {
            folioNum = "FO-" + bookingCode;
        } else {
            folioNum = "FO-" + datPhong.getId().substring(0, 8);
        }
        if (folioNum.length() > 20) {
            folioNum = folioNum.substring(0, 20);
        }

        SoKhach newFolio = SoKhach.builder()
                .folioNumber(folioNum)
                .datPhong(datPhong)
                .status(OpenClosedStatus.OPEN)
                .openedAt(LocalDateTime.now())
                .build();

        newFolio = soKhachRepository.save(newFolio);

        // Tạo dòng ghi nợ Tiền phòng ban đầu nếu có
        BigDecimal roomAmount = datPhong.getEstimatedTotal() != null ? datPhong.getEstimatedTotal() : BigDecimal.ZERO;
        if (roomAmount.compareTo(BigDecimal.ZERO) > 0) {
            giaoDichSoKhachRepository.insertFolioTransaction(
                    newFolio.getId(),
                    TransactionType.ROOM.name(),
                    Direction.DEBIT.name(),
                    roomAmount,
                    "Tiền phòng & Dịch vụ lưu trú",
                    SourceRefType.ROOM_NIGHT.name(),
                    datPhong.getId(),
                    LocalDate.now(),
                    null
            );
        }

        // Tạo dòng ghi có Thanh toán cọc / Đã trả trước nếu có
        BigDecimal deposit = datPhong.getDepositAmount() != null ? datPhong.getDepositAmount() : BigDecimal.ZERO;
        if (deposit.compareTo(BigDecimal.ZERO) > 0) {
            giaoDichSoKhachRepository.insertFolioTransaction(
                    newFolio.getId(),
                    TransactionType.PAYMENT.name(),
                    Direction.CREDIT.name(),
                    deposit,
                    "Tiền cọc trước Check-in",
                    SourceRefType.PAYMENT.name(),
                    datPhong.getId(),
                    LocalDate.now(),
                    null
            );
        }

        SoKhach finalFolio = soKhachRepository.findById(newFolio.getId()).orElse(newFolio);
        return toFolioResponse(finalFolio);
    }

    @Override
    @Transactional
    public List<FolioResponse> layTatCaFolioAdmin() {
        // Tự động kiểm tra các đơn đã CHECKED_IN nhưng chưa có Folio để cấp Folio tự động
        List<DatPhong> checkedInBookings = datPhongRepository.findAll().stream()
                .filter(dp -> dp.getStatus() != null && dp.getStatus().name().equals("CHECKED_IN"))
                .toList();

        for (DatPhong dp : checkedInBookings) {
            autoCreateFolioForCheckedInBooking(dp);
        }

        List<SoKhach> allFolios = soKhachRepository.findAll();
        return allFolios.stream().map(this::toFolioResponse).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public FolioResponse layChiTietFolio(String id) {
        SoKhach sk = soKhachRepository.findById(id)
                .orElseThrow(() -> new CommonException("Không tìm thấy Folio: " + id));
        return toFolioResponse(sk);
    }

    @Override
    @Transactional(readOnly = true)
    public FolioResponse layChiTietFolioTheoBookingId(String bookingId) {
        SoKhach sk = soKhachRepository.findByDatPhong_IdAndStatus(bookingId, OpenClosedStatus.OPEN)
                .orElseGet(() -> {
                    DatPhong dp = datPhongRepository.findById(bookingId).orElse(null);
                    if (dp != null && dp.getStatus() != null && dp.getStatus().name().equals("CHECKED_IN")) {
                        autoCreateFolioForCheckedInBooking(dp);
                        return soKhachRepository.findByDatPhong_IdAndStatus(bookingId, OpenClosedStatus.OPEN).orElse(null);
                    }
                    return null;
                });

        if (sk == null) {
            sk = soKhachRepository.findByDatPhong_Id(bookingId).orElse(null);
        }

        if (sk == null) {
            throw new CommonException("Khách hàng này chưa check-in phòng nên chưa có Folio lưu trú!");
        }
        return toFolioResponse(sk);
    }

    @Override
    @Transactional
    public FolioResponse ghiNoFolio(String folioId, FolioPostChargeRequest request, String username) {
        SoKhach sk = soKhachRepository.findById(folioId)
                .orElseThrow(() -> new CommonException("Không tìm thấy Folio: " + folioId));

        if (sk.getStatus() == OpenClosedStatus.CLOSED) {
            throw new CommonException("Folio này đã đóng, không thể ghi nợ hoặc thêm phí!");
        }

        NguoiDung user = username != null ? nguoiDungRepository.findByEmail(username).orElse(null) : null;
        String userId = user != null ? user.getId() : null;

        String sourceRefType = switch (request.getTransactionType()) {
            case FNB -> SourceRefType.FOOD_ORDER.name();
            case TOUR -> SourceRefType.TOUR_BOOKING.name();
            case PAYMENT -> SourceRefType.PAYMENT.name();
            default -> SourceRefType.MANUAL.name();
        };

        giaoDichSoKhachRepository.insertFolioTransaction(
                sk.getId(),
                request.getTransactionType().name(),
                request.getDirection().name(),
                request.getAmount(),
                request.getDescription(),
                sourceRefType,
                null,
                LocalDate.now(),
                userId
        );

        SoKhach updated = soKhachRepository.findById(folioId).orElse(sk);
        return toFolioResponse(updated);
    }

    @Override
    @Transactional
    public FolioResponse thanhToanQuyetToanFolio(String folioId, String username) {
        SoKhach sk = soKhachRepository.findById(folioId)
                .orElseThrow(() -> new CommonException("Không tìm thấy Folio: " + folioId));

        if (sk.getStatus() == OpenClosedStatus.CLOSED) {
            throw new CommonException("Folio này đã được quyết toán và đóng trước đó!");
        }

        FolioResponse current = toFolioResponse(sk);
        BigDecimal balance = current.getBalance() != null ? current.getBalance() : BigDecimal.ZERO;

        NguoiDung user = username != null ? nguoiDungRepository.findByEmail(username).orElse(null) : null;
        String userId = user != null ? user.getId() : null;

        // Nếu dư nợ > 0, tự động ghi nhận thanh toán quyết toán đủ
        if (balance.compareTo(BigDecimal.ZERO) > 0) {
            giaoDichSoKhachRepository.insertFolioTransaction(
                    sk.getId(),
                    TransactionType.PAYMENT.name(),
                    Direction.CREDIT.name(),
                    balance,
                    "Quyết toán toàn bộ dư nợ Folio khi Check-out",
                    SourceRefType.PAYMENT.name(),
                    sk.getDatPhong().getId(),
                    LocalDate.now(),
                    userId
            );
        }

        sk.setStatus(OpenClosedStatus.CLOSED);
        sk.setClosedAt(LocalDateTime.now());
        SoKhach updated = soKhachRepository.save(sk);

        return toFolioResponse(updated);
    }

    private FolioResponse toFolioResponse(SoKhach sk) {
        DatPhong dp = sk.getDatPhong();
        String roomNumber = null;
        String hangPhongName = null;
        String hangPhongCode = null;

        if (dp != null && dp.getDetails() != null && !dp.getDetails().isEmpty()) {
            roomNumber = dp.getDetails().stream()
                    .filter(d -> d.getPhong() != null && d.getPhong().getRoomNumber() != null)
                    .map(d -> d.getPhong().getRoomNumber())
                    .distinct()
                    .collect(Collectors.joining(", "));
            if (roomNumber.isBlank()) {
                roomNumber = null;
            }

            hangPhongName = dp.getDetails().stream()
                    .filter(d -> d.getHangPhong() != null && d.getHangPhong().getName() != null)
                    .map(d -> d.getHangPhong().getName())
                    .distinct()
                    .collect(Collectors.joining(", "));
            if (hangPhongName.isBlank()) {
                hangPhongName = null;
            }

            hangPhongCode = dp.getDetails().stream()
                    .filter(d -> d.getHangPhong() != null && d.getHangPhong().getCode() != null)
                    .map(d -> d.getHangPhong().getCode())
                    .distinct()
                    .collect(Collectors.joining(", "));
            if (hangPhongCode.isBlank()) {
                hangPhongCode = null;
            }
        }

        List<FolioTransactionResponse> txDtos = new ArrayList<>();
        BigDecimal totalDebit = BigDecimal.ZERO;
        BigDecimal totalCredit = BigDecimal.ZERO;

        if (sk.getTransactions() != null) {
            for (GiaoDichSoKhach tx : sk.getTransactions()) {
                if (tx.getDirection() == Direction.DEBIT) {
                    totalDebit = totalDebit.add(tx.getAmount());
                } else if (tx.getDirection() == CREDIT) {
                    totalCredit = totalCredit.add(tx.getAmount());
                }

                txDtos.add(FolioTransactionResponse.builder()
                        .id(tx.getId())
                        .soKhachId(sk.getId())
                        .transactionType(tx.getTransactionType())
                        .direction(tx.getDirection())
                        .amount(tx.getAmount())
                        .signedAmount(tx.getSignedAmount())
                        .description(tx.getDescription())
                        .sourceRefType(tx.getSourceRefType())
                        .sourceRefId(tx.getSourceRefId())
                        .businessDate(tx.getBusinessDate())
                        .postedAt(tx.getPostedAt())
                        .postedBy(tx.getPostedBy() != null ? tx.getPostedBy().getFullName() : null)
                        .build());
            }
        }

        BigDecimal balance = totalDebit.subtract(totalCredit);

        return FolioResponse.builder()
                .id(sk.getId())
                .folioNumber(sk.getFolioNumber())
                .datPhongId(dp != null ? dp.getId() : null)
                .bookingCode(dp != null ? dp.getBookingCode() : null)
                .contactName(dp != null ? dp.getContactName() : null)
                .contactPhone(dp != null ? dp.getContactPhone() : null)
                .contactEmail(dp != null ? dp.getContactEmail() : null)
                .roomNumber(roomNumber)
                .hangPhongName(hangPhongName)
                .hangPhongCode(hangPhongCode)
                .status(sk.getStatus())
                .openedAt(sk.getOpenedAt())
                .closedAt(sk.getClosedAt())
                .totalDebit(totalDebit)
                .totalCredit(totalCredit)
                .balance(balance)
                .transactions(txDtos)
                .build();
    }

    private static final Direction CREDIT = Direction.CREDIT;
}
