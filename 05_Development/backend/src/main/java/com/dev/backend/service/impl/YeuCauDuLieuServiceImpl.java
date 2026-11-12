package com.dev.backend.service.impl;

import com.dev.backend.constant.enums.AuditAction;
import com.dev.backend.constant.enums.BookingStatus;
import com.dev.backend.constant.enums.DataRequestStatus;
import com.dev.backend.constant.enums.DataRequestType;
import com.dev.backend.constant.enums.TableReservationStatus;
import com.dev.backend.constant.enums.UserStatus;
import com.dev.backend.dto.request.YeuCauDuLieuCreateRequest;
import com.dev.backend.dto.request.YeuCauDuLieuRejectRequest;
import com.dev.backend.dto.response.BaseResponsePaging;
import com.dev.backend.dto.response.YeuCauDuLieuResponse;
import com.dev.backend.entity.NguoiDung;
import com.dev.backend.entity.VaiTro;
import com.dev.backend.entity.YeuCauDuLieu;
import com.dev.backend.exception.customize.CommonException;
import com.dev.backend.repository.DatBanRepository;
import com.dev.backend.repository.DatPhongRepository;
import com.dev.backend.repository.DatTourRepository;
import com.dev.backend.repository.NguoiDungRepository;
import com.dev.backend.repository.YeuCauDuLieuRepository;
import com.dev.backend.security.SecurityUtils;
import com.dev.backend.service.AuditLogService;
import com.dev.backend.service.DataAnonymizationService;
import com.dev.backend.service.EmailService;
import com.dev.backend.service.YeuCauDuLieuService;
import com.dev.backend.service.entities.NguoiDungService;
import jakarta.persistence.criteria.Join;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataAccessException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;

/**
 * UC05 — Quyền xóa dữ liệu. Vòng đời: RECEIVED -> (duyệt) PROCESSING -> (thực thi) COMPLETED | (từ chối) REJECTED.
 * BR-LEGAL-05: audit mọi bước (REQUESTED, APPROVED, EXECUTED, REJECTED, ESCALATED, EXECUTION_FAILED).
 * Không @Transactional ở mức class: duyệt và thực thi chạy ở 2 transaction riêng (thực thi lỗi vẫn giữ trạng thái duyệt).
 */
@Service
@Slf4j
public class YeuCauDuLieuServiceImpl implements YeuCauDuLieuService {

    static final String TARGET_TYPE = "YEU_CAU_DU_LIEU";
    /** actor_role khi job định kỳ ghi audit. */
    static final String SYSTEM_ROLE = "SYSTEM";
    /** BR-BIZ-10 / EF05-A: đơn phòng đã thanh toán, chưa kết thúc */
    static final Set<BookingStatus> ACTIVE_BOOKING = Set.of(BookingStatus.CONFIRMED, BookingStatus.CHECKED_IN);
    /** Đơn tour đã thanh toán, chưa diễn ra */
    static final Set<BookingStatus> ACTIVE_TOUR = Set.of(BookingStatus.CONFIRMED);
    /** Đơn đang giữ phòng / chỗ tour chờ chuyển khoản — phải thanh toán hoặc bỏ đơn trước (tránh lệch tồn kho) */
    static final Set<BookingStatus> UNPAID_BOOKING = Set.of(BookingStatus.PENDING);
    /** Đặt bàn chưa kết thúc — ẩn danh lúc này làm nhà hàng mất liên hệ của bàn sắp tới */
    static final Set<TableReservationStatus> ACTIVE_TABLE =
            Set.of(TableReservationStatus.CONFIRMED, TableReservationStatus.SEATED);
    static final Set<DataRequestStatus> OPEN_REQUEST = Set.of(DataRequestStatus.RECEIVED, DataRequestStatus.PROCESSING);
    static final String OPEN_FOLIO_SQL = "SELECT COALESCE(SUM(v.balance),0) FROM v_so_du_folio v "
            + "JOIN dat_phong dp ON dp.id = v.dat_phong_id WHERE dp.nguoi_dung_id = ? AND v.status = 'OPEN'";

    private final YeuCauDuLieuRepository yeuCauDuLieuRepository;
    private final NguoiDungRepository nguoiDungRepository;
    private final DatPhongRepository datPhongRepository;
    private final DatTourRepository datTourRepository;
    private final DatBanRepository datBanRepository;
    private final DataAnonymizationService dataAnonymizationService;
    private final AuditLogService auditLogService;
    private final EmailService emailService;
    private final JdbcTemplate jdbcTemplate;
    private final NguoiDungService nguoiDungService;
    private final TransactionTemplate tx;
    private final int slaHours;

    public YeuCauDuLieuServiceImpl(YeuCauDuLieuRepository yeuCauDuLieuRepository,
                                   NguoiDungRepository nguoiDungRepository,
                                   DatPhongRepository datPhongRepository,
                                   DatTourRepository datTourRepository,
                                   DatBanRepository datBanRepository,
                                   DataAnonymizationService dataAnonymizationService,
                                   AuditLogService auditLogService,
                                   EmailService emailService,
                                   JdbcTemplate jdbcTemplate,
                                   NguoiDungService nguoiDungService,
                                   PlatformTransactionManager transactionManager,
                                   @Value("${app.data-retention.erasure-sla-hours:72}") int slaHours) {
        this.yeuCauDuLieuRepository = yeuCauDuLieuRepository;
        this.nguoiDungRepository = nguoiDungRepository;
        this.datPhongRepository = datPhongRepository;
        this.datTourRepository = datTourRepository;
        this.datBanRepository = datBanRepository;
        this.dataAnonymizationService = dataAnonymizationService;
        this.auditLogService = auditLogService;
        this.emailService = emailService;
        this.jdbcTemplate = jdbcTemplate;
        this.nguoiDungService = nguoiDungService;
        this.tx = new TransactionTemplate(transactionManager);
        this.slaHours = slaHours;
    }

    // ============================ KHÁCH ============================

    @Override
    @Transactional(noRollbackFor = CommonException.class)   // giữ bộ đếm sai mật khẩu khi ném lỗi (W1-m6)
    public YeuCauDuLieuResponse guiYeuCauXoa(YeuCauDuLieuCreateRequest request) {
        // Khóa dòng user: bộ đếm sai mật khẩu không bị đếm thiếu khi gửi song song
        NguoiDung user = nguoiDungRepository.findForUpdateByEmail(SecurityUtils.requireCurrentUser().getEmail())
                .orElseThrow(() -> new CommonException(HttpStatus.UNAUTHORIZED, "Bạn chưa đăng nhập"));
        String userId = user.getId();

        // Dữ liệu nhân sự xử lý theo quy trình khác — chỉ tài khoản khách (GUEST)
        boolean isStaff = user.getRoles().stream().map(VaiTro::getCode).anyMatch(c -> !"GUEST".equals(c));
        if (isStaff) {
            throw new CommonException(HttpStatus.FORBIDDEN,
                    "Tài khoản nhân viên không dùng chức năng này, vui lòng liên hệ quản trị viên");
        }
        // UseCase UC05: nhập lại mật khẩu để xác nhận
        // Sai mật khẩu tính vào bộ đếm khóa tạm như đăng nhập (BR-BIZ-02, W1-m6)
        nguoiDungService.verifyPasswordWithLockout(user, request.getPassword(), "Mật khẩu xác nhận không đúng",
                "data-erasure-request");
        if (yeuCauDuLieuRepository.existsByNguoiDung_IdAndRequestTypeAndStatusIn(
                userId, DataRequestType.ERASURE, OPEN_REQUEST)) {
            throw new CommonException(HttpStatus.CONFLICT, "Bạn đã có yêu cầu xóa dữ liệu đang được xử lý");
        }
        assertNoActiveBooking(userId);   // EF05-A / BR-BIZ-10

        String reason = request.getReason() == null || request.getReason().isBlank() ? null : request.getReason().trim();
        YeuCauDuLieu saved = yeuCauDuLieuRepository.save(YeuCauDuLieu.builder()
                .nguoiDung(user)
                .requestType(DataRequestType.ERASURE)
                .status(DataRequestStatus.RECEIVED)
                .reason(reason)
                .requestedAt(LocalDateTime.now())
                .build());

        auditLogService.log(AuditAction.DATA_ERASURE_REQUESTED, TARGET_TYPE, saved.getId(), "type=ERASURE");
        // Email Admin: chỉ mã yêu cầu, không kèm PII khách
        notifyAdmins("[PhucNguyen Resort] Yêu cầu xóa dữ liệu mới",
                "Có yêu cầu xóa dữ liệu cá nhân mới (mã " + saved.getId() + ").\n"
                        + "Vui lòng xét duyệt trong vòng " + slaHours + " giờ (NĐ 356/2025).");
        return toResponse(saved, LocalDateTime.now());
    }

    @Override
    @Transactional(readOnly = true)
    public List<YeuCauDuLieuResponse> cuaToi() {
        String userId = SecurityUtils.requireCurrentUser().getId();
        LocalDateTime now = LocalDateTime.now();
        return yeuCauDuLieuRepository.findByNguoiDung_IdOrderByRequestedAtDesc(userId).stream()
                .map(yc -> toResponse(yc, now)).toList();
    }

    // ============================ ADMIN ============================

    @Override
    @Transactional(readOnly = true)
    public BaseResponsePaging<YeuCauDuLieuResponse> layTatCaYeuCauAdmin(DataRequestStatus status, int page, int size) {
        LocalDateTime now = LocalDateTime.now();
        PageRequest pageRequest = PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 100),
                Sort.by(Sort.Direction.DESC, "requestedAt"));
        Page<YeuCauDuLieu> result = status == null
                ? yeuCauDuLieuRepository.findAll(pageRequest)
                : yeuCauDuLieuRepository.findByStatus(status, pageRequest);
        return BaseResponsePaging.<YeuCauDuLieuResponse>builder()
                .data(result.getContent().stream().map(request -> toResponse(request, now)).toList())
                .page(result.getNumber())
                .size(result.getSize())
                .total(result.getTotalElements())
                .build();
    }

    @Override
    public YeuCauDuLieuResponse duyetYeuCau(String id) {
        String adminId = SecurityUtils.requireCurrentUser().getId();

        // Transaction 1: duyệt (lỗi nghiệp vụ -> rollback, giữ RECEIVED)
        tx.executeWithoutResult(s -> approve(id, adminId));

        // Transaction 2: thực thi ngay; lỗi -> giữ PROCESSING để job thử lại (BR-LEGAL-03)
        executeSafely(id);

        return tx.execute(s -> toResponse(loadRequest(id), LocalDateTime.now()));
    }

    @Override
    @Transactional
    public YeuCauDuLieuResponse tuChoiYeuCau(String id, YeuCauDuLieuRejectRequest request) {
        String adminId = SecurityUtils.requireCurrentUser().getId();
        YeuCauDuLieu yc = yeuCauDuLieuRepository.findForUpdateById(id)
                .orElseThrow(() -> new CommonException(HttpStatus.NOT_FOUND, "Không tìm thấy yêu cầu"));
        if (yc.getStatus() != DataRequestStatus.RECEIVED) {
            throw new CommonException(HttpStatus.CONFLICT, "Chỉ từ chối được yêu cầu đang chờ duyệt");
        }
        LocalDateTime now = LocalDateTime.now();
        yc.setStatus(DataRequestStatus.REJECTED);
        yc.setRejectReason(request.getReason().trim());
        yc.setProcessedAt(now);
        yc.setProcessedBy(nguoiDungRepository.findById(adminId).orElse(null));
        yeuCauDuLieuRepository.save(yc);

        auditLogService.log(AuditAction.DATA_ERASURE_REJECTED, TARGET_TYPE, yc.getId(), null);
        String customerEmail = yc.getNguoiDung().getEmail();
        sendAfterCommit(customerEmail, "[PhucNguyen Resort] Yêu cầu xóa dữ liệu bị từ chối",
                "Xin chào,\n\nYêu cầu xóa dữ liệu cá nhân (mã " + yc.getId() + ") của bạn đã bị từ chối.\n"
                        + "Lý do: " + yc.getRejectReason() + "\n\nNếu cần hỗ trợ, vui lòng liên hệ khách sạn.");
        return toResponse(yc, now);
    }

    // ============================ JOB ============================

    @Override
    @Transactional
    public int escalateUnreviewed(LocalDateTime now) {
        List<YeuCauDuLieu> overdue = yeuCauDuLieuRepository.findByStatusAndRequestedAtLessThanEqualAndEscalatedAtIsNull(
                DataRequestStatus.RECEIVED, now.minusHours(slaHours));
        for (YeuCauDuLieu yc : overdue) {
            yc.setEscalatedAt(now);
            log.warn("EF05-B: yêu cầu xóa dữ liệu {} quá {}h chưa được xét duyệt", yc.getId(), slaHours);
            auditLogService.logAs(null, SYSTEM_ROLE, AuditAction.DATA_ERASURE_ESCALATED, TARGET_TYPE, yc.getId(),
                    "chưa duyệt quá " + slaHours + "h");
        }
        yeuCauDuLieuRepository.saveAll(overdue);
        if (!overdue.isEmpty()) {
            notifyAdmins("[PhucNguyen Resort] CẢNH BÁO: yêu cầu xóa dữ liệu quá hạn xét duyệt",
                    "Có " + overdue.size() + " yêu cầu xóa dữ liệu đã quá " + slaHours + " giờ chưa được xét duyệt:\n"
                            + String.join("\n", overdue.stream().map(YeuCauDuLieu::getId).toList())
                            + "\nVui lòng xử lý ngay (NĐ 356/2025).");
        }
        return overdue.size();
    }

    @Override
    public int retryProcessing(LocalDateTime now) {
        List<Object[]> pending = tx.execute(s -> yeuCauDuLieuRepository.findByStatus(DataRequestStatus.PROCESSING)
                .stream().map(yc -> new Object[]{yc.getId(), yc.getDueAt()}).toList());
        int done = 0;
        for (Object[] p : pending == null ? List.<Object[]>of() : pending) {
            String id = (String) p[0];
            LocalDateTime dueAt = (LocalDateTime) p[1];
            if (executeSafely(id)) {
                done++;
            } else if (dueAt != null && now.isAfter(dueAt)) {
                // BR-LEGAL-03: quá hạn 72h vẫn chưa thực thi được
                log.error("BR-LEGAL-03: yêu cầu xóa dữ liệu {} quá hạn thực thi {}h", id, slaHours);
                auditLogService.logAs(null, SYSTEM_ROLE, AuditAction.DATA_ERASURE_ESCALATED, TARGET_TYPE, id,
                        "quá hạn thực thi " + slaHours + "h");
            }
        }
        return done;
    }

    // ============================ HỖ TRỢ ============================

    private void approve(String id, String adminId) {
        YeuCauDuLieu yc = yeuCauDuLieuRepository.findForUpdateById(id)
                .orElseThrow(() -> new CommonException(HttpStatus.NOT_FOUND, "Không tìm thấy yêu cầu"));
        if (yc.getStatus() != DataRequestStatus.RECEIVED) {
            throw new CommonException(HttpStatus.CONFLICT, "Chỉ duyệt được yêu cầu đang chờ duyệt");
        }
        if (yc.getRequestType() != DataRequestType.ERASURE) {
            throw new CommonException(HttpStatus.CONFLICT, "Chỉ hỗ trợ duyệt yêu cầu xóa dữ liệu");
        }
        String userId = yc.getNguoiDung().getId();
        assertNoActiveBooking(userId);   // BR-BIZ-10: kiểm tra lại lúc duyệt
        if (openFolioBalance(userId).signum() != 0) {
            throw new CommonException(HttpStatus.CONFLICT, "Khách còn hóa đơn chưa thanh toán");
        }
        LocalDateTime now = LocalDateTime.now();
        yc.setStatus(DataRequestStatus.PROCESSING);
        yc.setApprovedAt(now);
        yc.setDueAt(now.plusHours(slaHours));            // BR-LEGAL-03
        yc.setProcessedBy(nguoiDungRepository.findById(adminId).orElse(null));
        yeuCauDuLieuRepository.save(yc);
        auditLogService.log(AuditAction.DATA_ERASURE_APPROVED, TARGET_TYPE, yc.getId(), "dueAt=" + yc.getDueAt());
    }

    /** Còn đơn đang hoạt động thì 409 — cùng 1 quy tắc cho gửi yêu cầu và duyệt. */
    private void assertNoActiveBooking(String userId) {
        String reason = activeBookingReason(userId);
        if (reason != null) throw new CommonException(HttpStatus.CONFLICT, reason);
    }

    /**
     * @return lý do chưa xóa được tài khoản, hoặc null. Xét cả đơn phòng lẫn đơn tour: đơn đã thanh toán chưa kết thúc,
     * và đơn chờ thanh toán (đang giữ phòng / chỗ — ẩn danh lúc này sẽ không trả lại tồn kho).
     */
    private String activeBookingReason(String userId) {
        if (datPhongRepository.existsByNguoiDung_IdAndStatusIn(userId, UNPAID_BOOKING)
                || datTourRepository.existsByNguoiDung_IdAndStatusIn(userId, UNPAID_BOOKING)) {
            return "Vui lòng thanh toán hoặc bỏ các đơn đang chờ thanh toán trước khi xóa tài khoản";
        }
        if (datPhongRepository.existsByNguoiDung_IdAndStatusIn(userId, ACTIVE_BOOKING)
                || datTourRepository.existsByNguoiDung_IdAndStatusIn(userId, ACTIVE_TOUR)) {
            return "Vui lòng hoàn tất các đặt chỗ (phòng, tour) trước khi xóa tài khoản";
        }
        if (datBanRepository.existsByNguoiDung_IdAndStatusInAndReservationDateGreaterThanEqual(
                userId, ACTIVE_TABLE, LocalDate.now())) {
            return "Vui lòng hoàn tất hoặc hủy các đặt bàn nhà hàng sắp tới trước khi xóa tài khoản";
        }
        return null;
    }

    private enum ExecOutcome { COMPLETED, SKIPPED, ACTIVE_BOOKING }

    /** Thực thi ẩn danh hóa ở transaction riêng. @return true nếu COMPLETED. */
    private boolean executeSafely(String id) {
        try {
            ExecOutcome outcome = tx.execute(s -> {
                YeuCauDuLieu yc = yeuCauDuLieuRepository.findForUpdateById(id).orElse(null);
                if (yc == null || yc.getStatus() != DataRequestStatus.PROCESSING) return ExecOutcome.SKIPPED;
                String userId = yc.getNguoiDung().getId();
                // W2-m1 / BR-BIZ-10: kiểm tra lại lúc thực thi (khách có thể đặt thêm sau khi được duyệt)
                if (activeBookingReason(userId) != null) return ExecOutcome.ACTIVE_BOOKING;
                String detail = dataAnonymizationService.anonymize(userId);
                yc.setStatus(DataRequestStatus.COMPLETED);
                yc.setProcessedAt(LocalDateTime.now());
                yeuCauDuLieuRepository.save(yc);
                audit(AuditAction.DATA_ERASURE_EXECUTED, yc.getId(), detail);
                return ExecOutcome.COMPLETED;
            });
            if (outcome == ExecOutcome.ACTIVE_BOOKING) {
                // Giữ PROCESSING, job thử lại khi khách hoàn tất booking
                log.warn("UC05: yêu cầu {} chưa thực thi vì khách còn đơn phòng / tour đang hoạt động", id);
                audit(AuditAction.DATA_ERASURE_EXECUTION_FAILED, id, "active_booking");
            }
            return outcome == ExecOutcome.COMPLETED;
        } catch (RuntimeException ex) {
            log.error("Thực thi xóa dữ liệu {} thất bại, giữ PROCESSING để thử lại", id, ex);
            audit(AuditAction.DATA_ERASURE_EXECUTION_FAILED, id, ex.getClass().getSimpleName());
            return false;
        }
    }

    /** Số dư folio còn mở của khách (view v_so_du_folio). View không truy vấn được -> bỏ qua kiểm tra (log warn). */
    private BigDecimal openFolioBalance(String userId) {
        try {
            BigDecimal v = jdbcTemplate.queryForObject(OPEN_FOLIO_SQL, BigDecimal.class, userId);
            return v == null ? BigDecimal.ZERO : v;
        } catch (DataAccessException ex) {
            log.warn("Không kiểm tra được số dư folio (v_so_du_folio): {}", ex.getMessage());
            return BigDecimal.ZERO;
        }
    }

    /** Admin thao tác -> actor từ SecurityContext; job định kỳ (không có SecurityContext) -> actor null, role SYSTEM. */
    private void audit(AuditAction action, String targetId, String detail) {
        if (SecurityUtils.currentUserId().isPresent()) {
            auditLogService.log(action, TARGET_TYPE, targetId, detail);
        } else {
            auditLogService.logAs(null, SYSTEM_ROLE, action, TARGET_TYPE, targetId, detail);
        }
    }

    private YeuCauDuLieu loadRequest(String id) {
        return yeuCauDuLieuRepository.findById(id)
                .orElseThrow(() -> new CommonException(HttpStatus.NOT_FOUND, "Không tìm thấy yêu cầu"));
    }

    private List<String> activeAdminEmails() {
        Specification<NguoiDung> spec = (root, query, cb) -> {
            Join<NguoiDung, VaiTro> r = root.join("roles");
            return cb.and(cb.equal(r.get("code"), "ADMIN"),
                    cb.equal(root.get("status"), UserStatus.ACTIVE),
                    cb.isNull(root.get("deletedAt")));
        };
        return nguoiDungRepository.findAll(spec).stream().map(NguoiDung::getEmail).toList();
    }

    private void notifyAdmins(String subject, String body) {
        for (String email : activeAdminEmails()) sendAfterCommit(email, subject, body);
    }

    private void sendAfterCommit(String to, String subject, String body) {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    safeSend(to, subject, body);
                }
            });
        } else {
            safeSend(to, subject, body);
        }
    }

    /** W1-m7: lỗi gửi mail không được làm hỏng nghiệp vụ đã commit (chỉ log, không lộ địa chỉ email). */
    private void safeSend(String to, String subject, String body) {
        try {
            emailService.send(to, subject, body);
        } catch (RuntimeException ex) {
            log.error("Không gửi được email (%s): {}".formatted("UC05"), ex.getClass().getSimpleName());
        }
    }

    private YeuCauDuLieuResponse toResponse(YeuCauDuLieu yc, LocalDateTime now) {
        boolean overdue = yc.getStatus() == DataRequestStatus.RECEIVED && yc.getRequestedAt() != null
                && yc.getRequestedAt().plusHours(slaHours).isBefore(now);
        return YeuCauDuLieuResponse.builder()
                .id(yc.getId())
                .nguoiDungId(yc.getNguoiDung().getId())
                .nguoiDungEmail(yc.getNguoiDung().getEmail())
                .nguoiDungHoTen(yc.getNguoiDung().getFullName())
                .requestType(yc.getRequestType())
                .status(yc.getStatus())
                .reason(yc.getReason())
                .requestedAt(yc.getRequestedAt())
                .approvedAt(yc.getApprovedAt())
                .dueAt(yc.getDueAt())
                .escalatedAt(yc.getEscalatedAt())
                .rejectReason(yc.getRejectReason())
                .processedAt(yc.getProcessedAt())
                .processedByEmail(yc.getProcessedBy() != null ? yc.getProcessedBy().getEmail() : null)
                .processedByName(yc.getProcessedBy() != null ? yc.getProcessedBy().getFullName() : null)
                .overdue(overdue)
                .build();
    }
}
