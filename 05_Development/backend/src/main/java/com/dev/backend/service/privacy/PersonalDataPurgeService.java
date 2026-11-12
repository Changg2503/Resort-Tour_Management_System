package com.dev.backend.service.privacy;

import com.dev.backend.constant.enums.AuditAction;
import com.dev.backend.constant.enums.BookingStatus;
import com.dev.backend.constant.enums.OpenClosedStatus;
import com.dev.backend.constant.enums.PurgeQueueStatus;
import com.dev.backend.constant.enums.PurgeTargetType;
import com.dev.backend.constant.enums.TableReservationStatus;
import com.dev.backend.dto.response.BaseResponsePaging;
import com.dev.backend.dto.response.HangChoXoaResponse;
import com.dev.backend.dto.response.HangChoXoaThongKeResponse;
import com.dev.backend.entity.HangChoXoaDuLieu;
import com.dev.backend.entity.NguoiDung;
import com.dev.backend.exception.customize.CommonException;
import com.dev.backend.mapper.HangChoXoaMapper;
import com.dev.backend.repository.HangChoXoaDuLieuRepository;
import com.dev.backend.repository.NguoiDungRepository;
import com.dev.backend.security.SecurityUtils;
import com.dev.backend.service.AuditLogService;
import jakarta.persistence.EntityManager;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Tự động xóa dữ liệu cá nhân THEO ĐƠN sau khi dịch vụ kết thúc (04_Implement/08_Data_Erasure_Request_Design.md).
 * - Đơn kết thúc được đưa vào hàng chờ với due_at = lúc vào hàng chờ + app.privacy.purge-after-hours (mặc định 7 ngày).
 * - Tới hạn: xóa liên hệ, CCCD, ghi chú của đơn; GIỮ số tiền / ngày / trạng thái (báo cáo, chứng từ kế toán).
 * - KHÔNG đụng tài khoản người đặt (A đặt hộ B -> xóa dữ liệu của B trên đơn, tài khoản A giữ nguyên),
 *   KHÔNG xóa khai báo lưu trú (Luật Cư trú — job BR-LEGAL-08 của DataRetentionScheduler lo).
 * Phân quyền ở controller: hoãn / gỡ hoãn = RECEPTIONIST, MANAGER, ADMIN; xóa ngay = chỉ ADMIN.
 */
@Service
@Slf4j
public class PersonalDataPurgeService {

    /** Thay cho họ tên liên hệ sau khi xóa (giữ được dòng đơn cho thống kê). */
    public static final String PURGED_NAME = "Khách đã ẩn danh";
    /** Thay cho người nhận trong nhật ký thông báo (cột NOT NULL). */
    public static final String PURGED_RECIPIENT = "[đã xóa]";
    static final String SYSTEM_ROLE = "SYSTEM";
    /** Gỡ hoãn: còn ít nhất 24 giờ trước khi xóa để nhân viên kịp hoãn lại nếu cần. */
    static final int RELEASE_GRACE_HOURS = 24;

    static final Set<BookingStatus> ROOM_ENDED =
            Set.of(BookingStatus.CHECKED_OUT, BookingStatus.NO_SHOW, BookingStatus.CANCELLED);
    static final Set<BookingStatus> TOUR_ENDED =
            Set.of(BookingStatus.COMPLETED, BookingStatus.NO_SHOW, BookingStatus.CANCELLED);
    static final Set<TableReservationStatus> TABLE_ENDED = Set.of(TableReservationStatus.COMPLETED,
            TableReservationStatus.NO_SHOW, TableReservationStatus.CANCELLED);
    /** Lỗi liên tiếp tới số lần này thì ghi audit + log ERROR một lần để admin xử lý. */
    public static final int ALERT_ATTEMPTS = 5;

    private final HangChoXoaDuLieuRepository hangChoRepository;
    private final HangChoXoaMapper hangChoXoaMapper;
    private final NguoiDungRepository nguoiDungRepository;
    private final AuditLogService auditLogService;
    private final EntityManager entityManager;
    private final int purgeAfterHours;

    public PersonalDataPurgeService(HangChoXoaDuLieuRepository hangChoRepository,
                                    HangChoXoaMapper hangChoXoaMapper,
                                    NguoiDungRepository nguoiDungRepository,
                                    AuditLogService auditLogService,
                                    EntityManager entityManager,
                                    @Value("${app.privacy.purge-after-hours:168}") int purgeAfterHours) {
        this.hangChoRepository = hangChoRepository;
        this.hangChoXoaMapper = hangChoXoaMapper;
        this.nguoiDungRepository = nguoiDungRepository;
        this.auditLogService = auditLogService;
        this.entityManager = entityManager;
        this.purgeAfterHours = purgeAfterHours;
    }

    // ───────────────────────────── Job ─────────────────────────────

    /**
     * Quét đơn đã kết thúc mà chưa có trong hàng chờ và đưa vào. Quét thay vì móc vào từng chỗ đổi trạng thái
     * (check-out, no-show, hủy quá hạn, HDV điểm danh...) nên không sót luồng nào; lệch thời điểm bắt đầu đếm
     * tối đa bằng chu kỳ job (1 giờ) so với thời hạn 7 ngày.
     * @return số đơn vừa vào hàng chờ
     */
    @Transactional
    public int enqueueEndedBookings() {
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime dueAt = now.plusHours(purgeAfterHours);
        int rooms = hangChoRepository.enqueueEndedRoomBookings(now, dueAt);
        int tours = hangChoRepository.enqueueEndedTourBookings(now, dueAt);
        int tables = hangChoRepository.enqueueEndedTableReservations(now, dueAt);
        if (rooms + tours + tables > 0) {
            auditLogService.logAs(null, SYSTEM_ROLE, AuditAction.PERSONAL_DATA_PURGE_SCHEDULED, "HANG_CHO_XOA", null,
                    "dat_phong=" + rooms + ", dat_tour=" + tours + ", dat_ban=" + tables
                            + ", purgeAfterHours=" + purgeAfterHours);
        }
        return rooms + tours + tables;
    }

    @Transactional(readOnly = true)
    public List<String> findDueIds(int limit) {
        return hangChoRepository.findDueIds(PurgeQueueStatus.SCHEDULED, LocalDateTime.now(), PageRequest.of(0, limit));
    }

    /**
     * Job: xóa một mục đã tới hạn (transaction riêng cho từng đơn). Khóa dòng và kiểm tra lại ngay trước khi xóa:
     * vẫn SCHEDULED (chưa bị hoãn), vẫn tới hạn, đơn vẫn ở trạng thái kết thúc.
     * @return true nếu đã xóa
     */
    @Transactional
    public boolean purgeDue(String entryId) {
        HangChoXoaDuLieu entry = hangChoRepository.findForUpdateById(entryId).orElse(null);
        if (entry == null || entry.getStatus() != PurgeQueueStatus.SCHEDULED
                || entry.getDueAt().isAfter(LocalDateTime.now())) {
            return false;
        }
        String notEligible = checkEligible(entry);
        if (notEligible != null) {
            entry.setLastError(notEligible);
            hangChoRepository.save(entry);
            log.warn("Hàng chờ xóa {}: bỏ qua — {}", entryId, notEligible);
            return false;
        }
        purgeTarget(entry);
        markPurged(entry, null);
        auditLogService.logAs(null, SYSTEM_ROLE, AuditAction.PERSONAL_DATA_PURGED, entry.getTargetType().name(),
                entry.getTargetId(), "trigger=" + entry.getTriggerStatus() + ", manual=false");
        return true;
    }

    /**
     * Job: ghi nhận lỗi để lần chạy sau thử lại (transaction xóa đã rollback).
     * Đúng lúc chạm ngưỡng ALERT_ATTEMPTS thì ghi audit PERSONAL_DATA_PURGE_STUCK (chỉ một lần, không spam).
     * @return số lần lỗi sau khi cộng (0 nếu mục không còn)
     */
    @Transactional
    public int recordFailure(String entryId, String error) {
        HangChoXoaDuLieu entry = hangChoRepository.findById(entryId).orElse(null);
        if (entry == null) return 0;
        int attempts = entry.getAttempts() + 1;
        entry.setAttempts(attempts);
        entry.setLastError(error == null ? null : error.substring(0, Math.min(255, error.length())));
        hangChoRepository.save(entry);
        if (attempts == ALERT_ATTEMPTS) {
            auditLogService.logAs(null, SYSTEM_ROLE, AuditAction.PERSONAL_DATA_PURGE_STUCK,
                    entry.getTargetType().name(), entry.getTargetId(), "attempts=" + attempts);
        }
        return attempts;
    }

    // ───────────────────────────── Nhân viên ─────────────────────────────

    /** dueSoon = chỉ mục có hạn trong 24 giờ tới (khớp thống kê dueWithin24h khi lọc kèm SCHEDULED). */
    @Transactional(readOnly = true)
    public BaseResponsePaging<HangChoXoaResponse> search(PurgeQueueStatus status, String keyword, boolean requestedOnly,
                                                         boolean dueSoon, int page, int size) {
        LocalDateTime dueBefore = dueSoon ? LocalDateTime.now().plusHours(24) : null;
        String code = keyword == null || keyword.isBlank() ? null : "%" + keyword.trim().toUpperCase() + "%";
        // Đang chờ / tạm hoãn: hạn gần nhất lên đầu; đã xóa: mới xóa lên đầu; tất cả: mới vào hàng chờ lên đầu
        Sort sort = status == null ? Sort.by(Sort.Direction.DESC, "enqueuedAt")
                : status == PurgeQueueStatus.PURGED ? Sort.by(Sort.Direction.DESC, "purgedAt")
                : Sort.by(Sort.Direction.ASC, "dueAt");
        Page<HangChoXoaDuLieu> result = hangChoRepository.search(status, code, requestedOnly, dueBefore,
                PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 100), sort));
        Map<String, String> codes = bookingCodes(result.getContent());
        return BaseResponsePaging.<HangChoXoaResponse>builder()
                .data(result.getContent().stream().map(entry -> toResponse(entry, codes.get(entry.getTargetId()))).toList())
                .page(result.getNumber())
                .size(result.getSize())
                .total(result.getTotalElements())
                .build();
    }

    @Transactional(readOnly = true)
    public HangChoXoaThongKeResponse thongKe() {
        return HangChoXoaThongKeResponse.builder()
                .scheduled(hangChoRepository.countByStatus(PurgeQueueStatus.SCHEDULED))
                .dueWithin24h(hangChoRepository.countByStatusAndDueAtBefore(PurgeQueueStatus.SCHEDULED,
                        LocalDateTime.now().plusHours(24)))
                .purgeRequested(hangChoRepository.countByStatusAndPurgeRequestedAtIsNotNull(PurgeQueueStatus.SCHEDULED))
                .onHold(hangChoRepository.countByStatus(PurgeQueueStatus.ON_HOLD))
                .purged(hangChoRepository.countByStatus(PurgeQueueStatus.PURGED))
                .purgeAfterHours(purgeAfterHours)
                .build();
    }

    /**
     * Khách yêu cầu xóa ngay (kể cả khách không có tài khoản): lễ tân xác minh khách (mã đơn + giấy tờ) rồi đánh dấu,
     * ADMIN thấy ở tab "Khách yêu cầu xóa ngay" và bấm Xóa ngay. Không đổi status: admin chưa xử lý thì tới hạn
     * job vẫn xóa như thường (NĐ 356/2025 Điều 5 khoản 4: thực hiện trong 20 ngày — thời hạn 7 ngày đã đáp ứng).
     */
    @Transactional
    public HangChoXoaResponse requestPurgeNow(String entryId, String verificationNote) {
        HangChoXoaDuLieu entry = lock(entryId);
        if (entry.getStatus() != PurgeQueueStatus.SCHEDULED) {
            throw new CommonException(HttpStatus.CONFLICT, entry.getStatus() == PurgeQueueStatus.ON_HOLD
                    ? "Đơn đang tạm hoãn — gỡ hoãn trước khi yêu cầu xóa ngay"
                    : "Dữ liệu của đơn này đã được xóa");
        }
        if (entry.getPurgeRequestedAt() != null) {
            throw new CommonException(HttpStatus.CONFLICT, "Đơn này đã được yêu cầu xóa ngay, đang chờ quản trị viên");
        }
        entry.setPurgeRequestedAt(LocalDateTime.now());
        entry.setPurgeRequestedBy(currentUser());
        entry.setPurgeRequestNote(verificationNote.trim());
        hangChoRepository.save(entry);
        auditLogService.log(AuditAction.PERSONAL_DATA_PURGE_REQUESTED, entry.getTargetType().name(), entry.getTargetId(),
                "entry=" + entry.getId());
        return toResponse(entry, bookingCode(entry));
    }

    /**
     * Tạm hoãn (khiếu nại, tra soát giao dịch, sự cố bảo hiểm tour). Đang hoãn thì cập nhật lý do.
     * Bỏ luôn yêu cầu xóa ngay (nếu có): đang tranh chấp thì ưu tiên giữ dữ liệu; admin không đồng ý xóa cũng dùng cách này.
     */
    @Transactional
    public HangChoXoaResponse hold(String entryId, String reason) {
        HangChoXoaDuLieu entry = lock(entryId);
        if (entry.getStatus() == PurgeQueueStatus.PURGED) {
            throw new CommonException(HttpStatus.CONFLICT, "Dữ liệu của đơn này đã được xóa, không thể tạm hoãn");
        }
        clearPurgeRequest(entry);
        entry.setStatus(PurgeQueueStatus.ON_HOLD);
        entry.setHoldReason(reason.trim());
        entry.setHeldBy(currentUser());
        entry.setHeldAt(LocalDateTime.now());
        hangChoRepository.save(entry);
        // Không ghi lý do vào audit: có thể chứa thông tin khách (BR-LEGAL-05)
        auditLogService.log(AuditAction.PERSONAL_DATA_PURGE_HELD, entry.getTargetType().name(), entry.getTargetId(),
                "entry=" + entry.getId());
        return toResponse(entry, bookingCode(entry));
    }

    /** Gỡ hoãn: đếm tiếp, hạn mới = max(hạn cũ, bây giờ + 24 giờ). */
    @Transactional
    public HangChoXoaResponse release(String entryId) {
        HangChoXoaDuLieu entry = lock(entryId);
        if (entry.getStatus() != PurgeQueueStatus.ON_HOLD) {
            throw new CommonException(HttpStatus.CONFLICT, "Đơn này không ở trạng thái tạm hoãn");
        }
        LocalDateTime minDue = LocalDateTime.now().plusHours(RELEASE_GRACE_HOURS);
        if (entry.getDueAt().isBefore(minDue)) entry.setDueAt(minDue);
        entry.setStatus(PurgeQueueStatus.SCHEDULED);
        entry.setHoldReason(null);
        entry.setHeldBy(null);
        entry.setHeldAt(null);
        hangChoRepository.save(entry);
        auditLogService.log(AuditAction.PERSONAL_DATA_PURGE_RELEASED, entry.getTargetType().name(), entry.getTargetId(),
                "entry=" + entry.getId() + ", dueAt=" + entry.getDueAt());
        return toResponse(entry, bookingCode(entry));
    }

    /** ADMIN xóa ngay (khách yêu cầu qua lễ tân). Đơn đang hoãn phải gỡ hoãn trước. */
    @Transactional
    public HangChoXoaResponse purgeNow(String entryId) {
        HangChoXoaDuLieu entry = lock(entryId);
        if (entry.getStatus() == PurgeQueueStatus.PURGED) {
            throw new CommonException(HttpStatus.CONFLICT, "Dữ liệu của đơn này đã được xóa");
        }
        if (entry.getStatus() == PurgeQueueStatus.ON_HOLD) {
            throw new CommonException(HttpStatus.CONFLICT, "Đơn đang tạm hoãn — gỡ hoãn trước khi xóa");
        }
        String notEligible = checkEligible(entry);
        if (notEligible != null) throw new CommonException(HttpStatus.CONFLICT, notEligible);
        String code = bookingCode(entry);
        purgeTarget(entry);
        markPurged(entry, currentUser());
        auditLogService.log(AuditAction.PERSONAL_DATA_PURGED, entry.getTargetType().name(), entry.getTargetId(),
                "trigger=" + entry.getTriggerStatus() + ", manual=true");
        return toResponse(entry, code);
    }

    // ───────────────────────────── Xóa dữ liệu ─────────────────────────────

    /** @return lý do không xóa được, hoặc null nếu đủ điều kiện. Đơn không còn tồn tại coi như đủ điều kiện. */
    private String checkEligible(HangChoXoaDuLieu entry) {
        return switch (entry.getTargetType()) {
            case DAT_PHONG -> {
                BookingStatus status = statusOf("DatPhong", entry.getTargetId());
                if (status == null) yield null;
                if (!ROOM_ENDED.contains(status)) yield "Đơn phòng đang ở trạng thái " + status;
                Long openFolio = entityManager.createQuery("select count(s) from SoKhach s "
                                + "where s.datPhong.id = :id and s.status = :open", Long.class)
                        .setParameter("id", entry.getTargetId())
                        .setParameter("open", OpenClosedStatus.OPEN)
                        .getSingleResult();
                yield openFolio > 0 ? "Folio của đơn còn mở (chưa quyết toán)" : null;
            }
            case DAT_TOUR -> {
                BookingStatus status = statusOf("DatTour", entry.getTargetId());
                yield status == null || TOUR_ENDED.contains(status) ? null : "Đơn tour đang ở trạng thái " + status;
            }
            case DAT_BAN -> {
                List<TableReservationStatus> rows = entityManager.createQuery(
                                "select b.status from DatBan b where b.id = :id", TableReservationStatus.class)
                        .setParameter("id", entry.getTargetId())
                        .getResultList();
                yield rows.isEmpty() || TABLE_ENDED.contains(rows.getFirst())
                        ? null : "Đặt bàn đang ở trạng thái " + rows.getFirst();
            }
        };
    }

    private BookingStatus statusOf(String entity, String id) {
        List<BookingStatus> rows = entityManager.createQuery(
                        "select e.status from " + entity + " e where e.id = :id", BookingStatus.class)
                .setParameter("id", id)
                .getResultList();
        return rows.isEmpty() ? null : rows.getFirst();
    }

    /** Đúng bảng 3.3 của tài liệu thiết kế. Idempotent: chạy lại trên đơn đã xóa không lỗi. */
    private void purgeTarget(HangChoXoaDuLieu entry) {
        String id = entry.getTargetId();
        String code = bookingCode(entry);
        switch (entry.getTargetType()) {
            case DAT_PHONG -> {
                entityManager.createQuery("update DatPhong d set d.contactName = :name, d.contactEmail = null, "
                                + "d.contactPhone = null, d.specialRequest = null, d.idNumberRaw = null, "
                                + "d.idNumberEncrypted = null, d.idNumberHash = null where d.id = :id")
                        .setParameter("name", PURGED_NAME)
                        .setParameter("id", id)
                        .executeUpdate();
                // Ghi chú món ăn có thể chứa dị ứng (dữ liệu sức khỏe)
                entityManager.createQuery("update DonMon m set m.note = null where m.datPhong.id = :id and m.note is not null")
                        .setParameter("id", id)
                        .executeUpdate();
                // JSON SePay chứa số tài khoản / nội dung chuyển khoản của người trả. GIỮ số tiền, mã, thời gian.
                entityManager.createQuery("update ThanhToan t set t.gatewayResponse = null "
                                + "where t.datPhong.id = :id and t.gatewayResponse is not null")
                        .setParameter("id", id)
                        .executeUpdate();
            }
            case DAT_TOUR -> {
                entityManager.createQuery("update DatTour t set t.contactName = :name, t.contactEmail = null, "
                                + "t.contactPhone = null, t.specialRequests = null, t.attendanceNote = null where t.id = :id")
                        .setParameter("name", PURGED_NAME)
                        .setParameter("id", id)
                        .executeUpdate();
                // Danh sách người tham gia: giữ số người + kết quả điểm danh, bỏ danh tính (mục 2.4c)
                entityManager.createQuery("update KhachThamGiaTour k set k.fullName = concat('Khách ', cast(k.sortOrder as String)), "
                                + "k.phone = null, k.dateOfBirth = null where k.datTour.id = :id")
                        .setParameter("id", id)
                        .executeUpdate();
                entityManager.createQuery("update ThanhToan t set t.gatewayResponse = null "
                                + "where t.datTour.id = :id and t.gatewayResponse is not null")
                        .setParameter("id", id)
                        .executeUpdate();
            }
            case DAT_BAN -> {
                // Đặt bàn không có mã đơn trong payload thông báo -> che nhật ký theo liên hệ gốc (lấy trước khi xóa)
                List<String> contacts = new ArrayList<>();
                entityManager.createQuery("select b.contactEmail, b.contactPhone from DatBan b where b.id = :id",
                                Object[].class)
                        .setParameter("id", id)
                        .getResultList()
                        .forEach(row -> {
                            if (row[0] != null) contacts.add((String) row[0]);
                            if (row[1] != null) contacts.add((String) row[1]);
                        });
                entityManager.createQuery("update DatBan b set b.contactName = :name, b.contactEmail = null, "
                                + "b.contactPhone = null, b.note = null where b.id = :id")
                        .setParameter("name", PURGED_NAME)
                        .setParameter("id", id)
                        .executeUpdate();
                if (!contacts.isEmpty()) {
                    entityManager.createNativeQuery("update nhat_ky_thong_bao set recipient = :masked "
                                    + "where recipient in (:contacts)")
                            .setParameter("masked", PURGED_RECIPIENT)
                            .setParameter("contacts", contacts)
                            .executeUpdate();
                }
            }
        }
        // Nhật ký Email/SMS đã gửi cho đơn: địa chỉ người nhận là dữ liệu cá nhân
        if (code != null) {
            entityManager.createNativeQuery("update nhat_ky_thong_bao set recipient = :masked "
                            + "where recipient <> :masked and JSON_UNQUOTE(JSON_EXTRACT(payload, '$.bookingCode')) = :code")
                    .setParameter("masked", PURGED_RECIPIENT)
                    .setParameter("code", code)
                    .executeUpdate();
        }
    }

    private void markPurged(HangChoXoaDuLieu entry, NguoiDung by) {
        entry.setStatus(PurgeQueueStatus.PURGED);
        entry.setPurgedAt(LocalDateTime.now());
        entry.setPurgedBy(by);
        entry.setLastError(null);
        hangChoRepository.save(entry);
    }

    // ───────────────────────────── Tiện ích ─────────────────────────────

    private static void clearPurgeRequest(HangChoXoaDuLieu entry) {
        entry.setPurgeRequestedAt(null);
        entry.setPurgeRequestedBy(null);
        entry.setPurgeRequestNote(null);
    }

    private HangChoXoaDuLieu lock(String entryId) {
        return hangChoRepository.findForUpdateById(entryId)
                .orElseThrow(() -> new CommonException(HttpStatus.NOT_FOUND, "Không tìm thấy mục trong hàng chờ xóa"));
    }

    private NguoiDung currentUser() {
        return SecurityUtils.currentUserId().map(nguoiDungRepository::getReferenceById).orElse(null);
    }

    private String bookingCode(HangChoXoaDuLieu entry) {
        return bookingCodes(List.of(entry)).get(entry.getTargetId());
    }

    /** Lấy mã đơn cho cả trang bằng 2 truy vấn (tránh N+1). */
    private Map<String, String> bookingCodes(List<HangChoXoaDuLieu> entries) {
        List<String> roomIds = new ArrayList<>();
        List<String> tourIds = new ArrayList<>();
        List<String> tableIds = new ArrayList<>();
        for (HangChoXoaDuLieu entry : entries) {
            switch (entry.getTargetType()) {
                case DAT_PHONG -> roomIds.add(entry.getTargetId());
                case DAT_TOUR -> tourIds.add(entry.getTargetId());
                case DAT_BAN -> tableIds.add(entry.getTargetId());
            }
        }
        Map<String, String> codes = new HashMap<>();
        loadCodes("DatPhong", roomIds, codes);
        loadCodes("DatTour", tourIds, codes);
        loadTableLabels(tableIds, codes);
        return codes;
    }

    private void loadCodes(String entity, List<String> ids, Map<String, String> into) {
        if (ids.isEmpty()) return;
        entityManager.createQuery("select e.id, e.bookingCode from " + entity + " e where e.id in :ids", Object[].class)
                .setParameter("ids", ids)
                .getResultList()
                .forEach(row -> into.put((String) row[0], (String) row[1]));
    }

    /** Đặt bàn không có mã đơn -> hiển thị "Bàn {số bàn} · {ngày}" (không chứa dữ liệu cá nhân). */
    private void loadTableLabels(List<String> ids, Map<String, String> into) {
        if (ids.isEmpty()) return;
        entityManager.createQuery("select b.id, b.banAn.tableNumber, b.reservationDate from DatBan b where b.id in :ids",
                        Object[].class)
                .setParameter("ids", ids)
                .getResultList()
                .forEach(row -> into.put((String) row[0], "Bàn " + row[1] + " · " + row[2]));
    }

    /** Map qua MapStruct; mã đơn không nằm trên entity hàng chờ nên gán sau. */
    private HangChoXoaResponse toResponse(HangChoXoaDuLieu entry, String bookingCode) {
        HangChoXoaResponse response = hangChoXoaMapper.toResponse(entry);
        response.setBookingCode(bookingCode);
        return response;
    }
}
