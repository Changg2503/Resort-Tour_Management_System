package com.dev.backend.service;

import com.dev.backend.constant.enums.AuditAction;
import com.dev.backend.constant.enums.BookingStatus;
import com.dev.backend.constant.enums.ConsentType;
import com.dev.backend.constant.enums.UserStatus;
import com.dev.backend.entity.DatPhong;
import com.dev.backend.entity.DongYDuLieu;
import com.dev.backend.entity.HoSoKhach;
import com.dev.backend.entity.NguoiDung;
import com.dev.backend.exception.customize.CommonException;
import com.dev.backend.repository.DatPhongRepository;
import com.dev.backend.repository.DongYDuLieuRepository;
import com.dev.backend.repository.HoSoKhachRepository;
import com.dev.backend.repository.NguoiDungRepository;
import com.dev.backend.service.privacy.PersonalDataPurgeService;
import jakarta.persistence.EntityManager;
import jakarta.persistence.TypedQuery;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.security.SecureRandom;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Base64;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * UC05 — ẩn danh hóa dữ liệu cá nhân của khách (BR-LEGAL-04, BR-DATA-04), cùng quy tắc với SP sp_an_danh_hoa_khach.
 * GIỮ chứng từ kế toán: số tiền/ngày/trạng thái booking, hóa đơn, thanh toán, folio (BR05-2, BR-LEGAL-08 ≥5 năm).
 * Idempotent: chạy lại trên tài khoản đã ẩn danh không lỗi (job thử lại — BR-LEGAL-03).
 */
@Service
@Slf4j
@RequiredArgsConstructor
public class DataAnonymizationService {

    public static final String ANONYMIZED_EMAIL_DOMAIN = "@anonymized.local";
    static final String TARGET_TYPE = "NGUOI_DUNG";
    static final String SYSTEM_ROLE = "SYSTEM";
    /** BR-LEGAL-08: còn booking đang hoạt động thì không xóa ảnh giấy tờ. */
    static final Set<BookingStatus> RETENTION_ACTIVE_BOOKING =
            Set.of(BookingStatus.PENDING, BookingStatus.CONFIRMED, BookingStatus.CHECKED_IN);

    private final NguoiDungRepository nguoiDungRepository;
    private final HoSoKhachRepository hoSoKhachRepository;
    private final DatPhongRepository datPhongRepository;
    private final DongYDuLieuRepository dongYDuLieuRepository;
    private final IdDocumentStorageService idDocumentStorageService;
    private final ConsentService consentService;
    private final RefreshTokenService refreshTokenService;
    private final PasswordEncoder passwordEncoder;
    private final EmailService emailService;
    private final AuditLogService auditLogService;
    private final EntityManager entityManager;
    private final SecureRandom secureRandom = new SecureRandom();

    /**
     * Mã ngắn của tài khoản: 8 ký tự hex CUỐI của id (bỏ dấu '-'). Lấy cuối vì đầu id có thể trùng nhau
     * (id dữ liệu mẫu đều bắt đầu bằng 10000000-...), còn phần cuối của UUID ngẫu nhiên.
     */
    static String shortId(String userId) {
        String compact = userId.replace("-", "").toLowerCase(Locale.ROOT);
        return compact.substring(Math.max(0, compact.length() - 8));
    }

    /** Chuỗi thay cho họ tên: "Anon_" + mã ngắn, vd Anon_1a2b3c4d (giống SP). */
    public static String anonymousName(String userId) {
        return "Anon_" + shortId(userId);
    }

    /**
     * Email thay thế: anon_1a2b3c4d@anonymized.local. Không dùng SHA-256(email gốc) nữa: chuỗi 64 ký tự quá dài,
     * và băm email dò ngược được bằng từ điển email. Trùng (rất hiếm, cột email UNIQUE) -> dùng cả 32 ký tự id.
     */
    String anonymousEmail(String userId) {
        String email = "anon_" + shortId(userId) + ANONYMIZED_EMAIL_DOMAIN;
        if (!nguoiDungRepository.existsByEmail(email)) return email;
        return "anon_" + userId.replace("-", "").toLowerCase(Locale.ROOT) + ANONYMIZED_EMAIL_DOMAIN;
    }

    /**
     * Ẩn danh hóa toàn bộ dữ liệu cá nhân của khách trong 1 transaction.
     * @return tóm tắt cho audit DATA_ERASURE_EXECUTED (chỉ số đếm, không PII)
     */
    @Transactional
    public String anonymize(String userId) {
        NguoiDung user = nguoiDungRepository.findById(userId)
                .orElseThrow(() -> new CommonException(HttpStatus.NOT_FOUND, "Không tìm thấy người dùng"));
        // W2-m5: nhận diện theo trạng thái, không theo đuôi email (người dùng có thể đăng ký x@anonymized.local)
        boolean alreadyAnonymized = user.getStatus() == UserStatus.ANONYMIZED || user.getAnonymizedAt() != null;
        // Lấy email gốc TRƯỚC khi xóa để gửi xác nhận
        String originalEmail = alreadyAnonymized ? null : user.getEmail();
        String anonName = anonymousName(userId);
        LocalDateTime now = LocalDateTime.now();

        // 1. Hồ sơ định danh + file ảnh CCCD (file xóa SAU commit: DB rollback thì không mất file nửa chừng)
        hoSoKhachRepository.findByNguoiDung_Id(userId).ifPresent(hoSo -> deleteHoSo(user, hoSo));

        // 2. Thu hồi mọi consent còn hiệu lực (giữ bản ghi làm bằng chứng — BR-LEGAL-02)
        Set<ConsentType> activeTypes = EnumSet.noneOf(ConsentType.class);
        for (DongYDuLieu d : dongYDuLieuRepository.findByNguoiDung_Id(userId)) {
            if (Boolean.TRUE.equals(d.getGranted()) && d.getRevokedAt() == null) activeTypes.add(d.getConsentType());
        }
        activeTypes.forEach(type -> consentService.revoke(userId, type));

        // 2b. Gom địa chỉ liên hệ + mã đơn TRƯỚC khi xóa — dùng để che nhật ký thông báo (bước 4e),
        //     vì nhat_ky_thong_bao không có khóa ngoại tới người dùng.
        Set<String> contacts = collectContacts(user, userId);
        List<String> bookingCodes = collectBookingCodes(userId);

        // 3. Đặt phòng: xóa liên hệ, số giấy tờ, ghi chú tự do (W2-m7); GIỮ số tiền/ngày/trạng thái (chứng từ kế toán).
        //    Không còn tự hủy đơn PENDING ở đây: YeuCauDuLieuService chặn xóa khi còn đơn chờ thanh toán, vì hủy thẳng
        //    trạng thái sẽ không trả phòng / chỗ tour đang giữ và không đóng yêu cầu thanh toán SePay.
        List<DatPhong> bookings = datPhongRepository.findByNguoiDung_IdOrderByCreatedAtDesc(userId);
        for (DatPhong booking : bookings) {
            booking.setContactName(anonName);
            booking.setContactEmail(null);
            booking.setContactPhone(null);
            booking.setSpecialRequest(null);
            clearLegacyIdNumber(booking);
            booking.setIdNumberEncrypted(null);
            booking.setIdNumberHash(null);
        }
        datPhongRepository.saveAll(bookings);

        // 3b. Thanh toán: gateway_response (JSON cổng thanh toán có thể chứa thông tin thẻ — UC05 bước 7).
        //     GIỮ số tiền, mã giao dịch, trạng thái (chứng từ kế toán).
        entityManager.createQuery("update ThanhToan t set t.gatewayResponse = null where t.gatewayResponse is not null and ("
                        + "t.datPhong.id in (select d.id from DatPhong d where d.nguoiDung.id = :uid) "
                        + "or t.donMon.id in (select m.id from DonMon m where m.nguoiDung.id = :uid) "
                        + "or t.datTour.id in (select r.id from DatTour r where r.nguoiDung.id = :uid))")
                .setParameter("uid", userId)
                .executeUpdate();

        // 4. Đặt bàn nhà hàng: tên/SĐT liên hệ + ghi chú (W2-m7)
        entityManager.createQuery("update DatBan d set d.contactName = :name, d.contactPhone = null, d.contactEmail = null, d.note = null "
                        + "where d.nguoiDung.id = :uid")
                .setParameter("name", anonName)
                .setParameter("uid", userId)
                .executeUpdate();

        // 4b. W2-M1: đặt tour — liên hệ, ghi chú yêu cầu đặc biệt (có thể chứa sức khỏe), ghi chú điểm danh của HDV
        entityManager.createQuery("update DatTour t set t.contactName = :name, t.contactEmail = null, "
                        + "t.contactPhone = null, t.specialRequests = null, t.attendanceNote = null "
                        + "where t.nguoiDung.id = :uid")
                .setParameter("name", anonName)
                .setParameter("uid", userId)
                .executeUpdate();

        // 4b'. UC16: người tham gia tour do user đặt — họ tên/SĐT/ngày sinh
        entityManager.createQuery("update KhachThamGiaTour k set k.fullName = :name, k.phone = null, k.dateOfBirth = null "
                        + "where k.datTour.id in (select t.id from DatTour t where t.nguoiDung.id = :uid)")
                .setParameter("name", anonName)
                .setParameter("uid", userId)
                .executeUpdate();

        // 4c. W2-m7: ghi chú đơn món (có thể chứa dị ứng = dữ liệu sức khỏe) — của user hoặc gắn booking của user
        entityManager.createQuery("update DonMon m set m.note = null where m.note is not null and ("
                        + "m.nguoiDung.id = :uid or m.datPhong.id in (select d.id from DatPhong d where d.nguoiDung.id = :uid))")
                .setParameter("uid", userId)
                .executeUpdate();

        // 4e. Nhật ký Email/SMS: người nhận là dữ liệu liên hệ — che theo địa chỉ gốc và theo mã đơn của khách
        int notificationMasked = maskNotificationLog(contacts, bookingCodes);

        // 4f. Đánh giá: xóa nội dung khách tự viết (có thể chứa thông tin cá nhân); GIỮ số sao cho điểm trung bình tour
        int reviewCleared = entityManager.createQuery("update DanhGia g set g.comment = null "
                        + "where g.nguoiDung.id = :uid and g.comment is not null")
                .setParameter("uid", userId)
                .executeUpdate();

        // 4d. W2-M2: khai báo lưu trú — xóa của booking đã CHECKED_OUT và ĐÃ khai báo công an (exported_at);
        //     còn lại (chưa khai báo / đang lưu trú) GIỮ theo nghĩa vụ Luật Cư trú, job BR-LEGAL-08 xử lý sau.
        int residenceDeleted = entityManager.createQuery("delete from KhaiBaoLuuTru k where k.exportedAt is not null "
                        + "and k.chiTietDatPhong.id in (select c.id from ChiTietDatPhong c "
                        + "where c.datPhong.nguoiDung.id = :uid and c.datPhong.status = :checkedOut)")
                .setParameter("uid", userId)
                .setParameter("checkedOut", BookingStatus.CHECKED_OUT)
                .executeUpdate();
        long residenceKept = count(entityManager.createQuery("select count(k) from KhaiBaoLuuTru k "
                        + "join k.chiTietDatPhong c join c.datPhong d where d.nguoiDung.id = :uid", Long.class)
                .setParameter("uid", userId));
        if (residenceKept > 0) {
            log.warn("UC05: giữ {} bản khai báo lưu trú của người dùng {} (chưa khai báo công an / chưa check-out)",
                    residenceKept, userId);
        }

        // 5. Tài khoản: ẩn danh + soft delete (BR-DATA-04), mật khẩu ngẫu nhiên không ai biết
        if (!alreadyAnonymized) {
            user.setEmail(anonymousEmail(userId));
        }
        user.setFullName(anonName);
        user.setPhone(null);
        user.setPasswordHash(passwordEncoder.encode(randomSecret()));
        user.setVerificationToken(null);
        user.setTempPasswordHash(null);
        user.setTempPasswordExpiresAt(null);
        user.setVerificationExpiresAt(null);
        user.setStatus(UserStatus.ANONYMIZED);
        if (user.getAnonymizedAt() == null) user.setAnonymizedAt(now);
        if (user.getDeletedAt() == null) user.setDeletedAt(now);
        user.setMustChangePassword(false);
        user.setFailedLoginCount(0);
        user.setLockedUntil(null);
        nguoiDungRepository.save(user);

        // 6. Cắt mọi phiên đăng nhập
        refreshTokenService.revokeAllForUser(userId);

        if (originalEmail != null) {
            sendAfterCommit(originalEmail, "[PhucNguyen Resort] Dữ liệu cá nhân của bạn đã được xóa",
                    "Xin chào,\n\nYêu cầu xóa dữ liệu cá nhân của bạn đã được thực hiện theo Nghị định 356/2025.\n"
                            + "Tài khoản đã được ẩn danh hóa và không thể đăng nhập lại. Chứng từ kế toán (hóa đơn, "
                            + "thanh toán) được lưu trữ theo quy định pháp luật và không còn gắn với thông tin cá nhân của bạn.\n"
                            + "Thông tin khai báo lưu trú chưa gửi cơ quan công an được giữ theo Luật Cư trú và sẽ tự xóa "
                            + "30 ngày sau khi trả phòng và đã khai báo.\n\n"
                            + "Trân trọng.");
        }
        log.info("Đã ẩn danh hóa người dùng {}", userId);
        return "residence_deleted=" + residenceDeleted
                + ", residence_kept=" + residenceKept
                + ", notification_masked=" + notificationMasked
                + ", review_cleared=" + reviewCleared;
    }

    /**
     * BR-LEGAL-08: xóa ảnh giấy tờ (file + các cột id_document_*) — giữ số giấy tờ đã mã hóa.
     * W2-m2: khóa dòng hồ sơ và KIỂM TRA LẠI điều kiện ngay trước khi xóa (ảnh tải trước cutoff, không còn booking
     * đang hoạt động, không có lần check-out sau cutoff) — tránh xóa ảnh vừa tải lên sau lúc job truy vấn.
     * @return true nếu có ảnh bị xóa
     */
    @Transactional
    public boolean purgeIdDocument(String userId, LocalDate cutoff, int daysAfterCheckout) {
        HoSoKhach hoSo = hoSoKhachRepository.findForUpdateByNguoiDungId(userId).orElse(null);
        if (hoSo == null || hoSo.getIdDocumentImageUrl() == null) return false;
        LocalDateTime uploadedAt = hoSo.getIdDocumentUploadedAt();
        if (uploadedAt != null && !uploadedAt.isBefore(cutoff.atStartOfDay())) return false;
        if (datPhongRepository.existsByNguoiDung_IdAndStatusIn(userId, RETENTION_ACTIVE_BOOKING)) return false;
        if (datPhongRepository.existsByNguoiDung_IdAndStatusAndCheckOutDateAfter(userId, BookingStatus.CHECKED_OUT, cutoff)) {
            return false;
        }
        deleteFileAfterCommit(hoSo.getIdDocumentImageUrl());
        hoSo.setIdDocumentImageUrl(null);
        hoSo.setIdDocumentMime(null);
        hoSo.setIdDocumentUploadedAt(null);
        hoSoKhachRepository.save(hoSo);
        // Job hệ thống: actor null
        auditLogService.logAs(null, SYSTEM_ROLE, AuditAction.ID_DOCUMENT_RETENTION_PURGE, TARGET_TYPE, userId,
                "daysAfterCheckout=" + daysAfterCheckout);
        return true;
    }

    /**
     * W2-M2 (quyết định Lead): khai báo lưu trú giữ tới {daysAfterCheckout} ngày sau check-out VÀ đã khai báo công an
     * (exported_at IS NOT NULL) -> xóa. Chưa khai báo -> KHÔNG xóa (nghĩa vụ Luật Cư trú): log WARN + audit pending_export.
     * @return số bản ghi đã xóa
     */
    @Transactional
    public int purgeResidenceDeclarations(LocalDate cutoff, int daysAfterCheckout) {
        int deleted = entityManager.createQuery("delete from KhaiBaoLuuTru k where k.exportedAt is not null "
                        + "and k.chiTietDatPhong.id in (select c.id from ChiTietDatPhong c "
                        + "where c.datPhong.status = :checkedOut and c.datPhong.checkOutDate <= :cutoff)")
                .setParameter("checkedOut", BookingStatus.CHECKED_OUT)
                .setParameter("cutoff", cutoff)
                .executeUpdate();
        long pending = count(entityManager.createQuery("select count(k) from KhaiBaoLuuTru k "
                        + "join k.chiTietDatPhong c join c.datPhong d where k.exportedAt is null "
                        + "and d.status = :checkedOut and d.checkOutDate <= :cutoff", Long.class)
                .setParameter("checkedOut", BookingStatus.CHECKED_OUT)
                .setParameter("cutoff", cutoff));
        if (pending > 0) {
            log.warn("BR-LEGAL-08: {} bản khai báo lưu trú quá {} ngày sau check-out nhưng CHƯA khai báo công an — giữ lại",
                    pending, daysAfterCheckout);
        }
        if (deleted > 0 || pending > 0) {
            auditLogService.logAs(null, SYSTEM_ROLE, AuditAction.ID_DOCUMENT_RETENTION_PURGE, "KHAI_BAO_LUU_TRU", null,
                    "deleted=" + deleted + ", pending_export=" + pending + ", daysAfterCheckout=" + daysAfterCheckout);
        }
        return deleted;
    }

    /** Email / SĐT của tài khoản và mọi liên hệ ghi trên đơn phòng, tour, bàn của khách (bỏ giá trị rỗng). */
    private Set<String> collectContacts(NguoiDung user, String userId) {
        Set<String> contacts = new HashSet<>();
        contacts.add(user.getEmail());
        contacts.add(user.getPhone());
        for (String entity : List.of("DatPhong", "DatTour", "DatBan")) {
            entityManager.createQuery("select e.contactEmail, e.contactPhone from " + entity
                            + " e where e.nguoiDung.id = :uid", Object[].class)
                    .setParameter("uid", userId)
                    .getResultList()
                    .forEach(row -> {
                        contacts.add((String) row[0]);
                        contacts.add((String) row[1]);
                    });
        }
        contacts.removeIf(value -> value == null || value.isBlank());
        return contacts;
    }

    private List<String> collectBookingCodes(String userId) {
        List<String> codes = new ArrayList<>();
        for (String entity : List.of("DatPhong", "DatTour")) {
            codes.addAll(entityManager.createQuery("select e.bookingCode from " + entity
                            + " e where e.nguoiDung.id = :uid and e.bookingCode is not null", String.class)
                    .setParameter("uid", userId)
                    .getResultList());
        }
        return codes;
    }

    /** Che người nhận trong nhật ký thông báo (cột NOT NULL nên thay bằng "[đã xóa]", giống cơ chế xóa theo đơn). */
    private int maskNotificationLog(Set<String> contacts, List<String> bookingCodes) {
        int masked = 0;
        if (!contacts.isEmpty()) {
            masked += entityManager.createNativeQuery("update nhat_ky_thong_bao set recipient = :masked "
                            + "where recipient in (:contacts)")
                    .setParameter("masked", PersonalDataPurgeService.PURGED_RECIPIENT)
                    .setParameter("contacts", contacts)
                    .executeUpdate();
        }
        if (!bookingCodes.isEmpty()) {
            masked += entityManager.createNativeQuery("update nhat_ky_thong_bao set recipient = :masked "
                            + "where recipient <> :masked "
                            + "and JSON_UNQUOTE(JSON_EXTRACT(payload, '$.bookingCode')) in (:codes)")
                    .setParameter("masked", PersonalDataPurgeService.PURGED_RECIPIENT)
                    .setParameter("codes", bookingCodes)
                    .executeUpdate();
        }
        return masked;
    }

    private static long count(TypedQuery<Long> query) {
        Long n = query.getSingleResult();
        return n == null ? 0 : n;
    }

    private void deleteHoSo(NguoiDung user, HoSoKhach hoSo) {
        deleteFileAfterCommit(hoSo.getIdDocumentImageUrl());
        user.setHoSoKhach(null);      // orphanRemoval, tránh cascade lưu lại bản ghi đã xóa
        hoSoKhachRepository.delete(hoSo);
    }

    /**
     * Xóa file ảnh giấy tờ sau khi transaction commit (không có transaction -> xóa ngay). Lỗi xóa file chỉ log
     * (file đã mã hóa AES-GCM, không còn con trỏ trong DB); không làm hỏng nghiệp vụ đã commit.
     */
    private void deleteFileAfterCommit(String key) {
        if (key == null) return;
        Runnable delete = () -> {
            try {
                idDocumentStorageService.delete(key);
            } catch (RuntimeException ex) {
                log.error("Không xóa được file giấy tờ {} sau commit: {}", key, ex.getClass().getSimpleName());
            }
        };
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    delete.run();
                }
            });
        } else {
            delete.run();
        }
    }

    @SuppressWarnings("deprecation")
    private static void clearLegacyIdNumber(DatPhong dp) {
        dp.setIdNumberRaw(null);
    }

    private String randomSecret() {
        byte[] buf = new byte[32];
        secureRandom.nextBytes(buf);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(buf);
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
            log.error("Không gửi được email (%s): {}".formatted("UC05 ẩn danh"), ex.getClass().getSimpleName());
        }
    }
}
