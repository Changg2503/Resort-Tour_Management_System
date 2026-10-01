package com.dev.backend.service.impl;

import com.dev.backend.constant.enums.AuditAction;
import com.dev.backend.constant.enums.ConsentType;
import com.dev.backend.constant.enums.IdType;
import com.dev.backend.dto.request.HoSoKhachUpdateRequest;
import com.dev.backend.dto.response.ConsentResponse;
import com.dev.backend.dto.response.HoSoGiayToFile;
import com.dev.backend.dto.response.HoSoKhachResponse;
import com.dev.backend.entity.DongYDuLieu;
import com.dev.backend.entity.HoSoKhach;
import com.dev.backend.entity.NguoiDung;
import com.dev.backend.exception.customize.CommonException;
import com.dev.backend.repository.HoSoKhachRepository;
import com.dev.backend.repository.NguoiDungRepository;
import com.dev.backend.security.SecurityUtils;
import com.dev.backend.security.crypto.CryptoService;
import com.dev.backend.service.AuditLogService;
import com.dev.backend.service.ConsentService;
import com.dev.backend.service.FileScanner;
import com.dev.backend.service.FileTypeDetector;
import com.dev.backend.service.FileTypeDetector.DetectedFileType;
import com.dev.backend.service.HoSoKhachService;
import com.dev.backend.service.IdDocumentStorageService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.regex.Pattern;

@Slf4j
@Service
public class HoSoKhachServiceImpl implements HoSoKhachService {

    static final String TARGET_TYPE = "HO_SO_KHACH";

    private static final Pattern CCCD_PATTERN = Pattern.compile("^\\d{12}$");
    private static final Pattern PASSPORT_PATTERN = Pattern.compile("^[A-Z0-9]{6,9}$");
    private static final Pattern OTHER_ID_PATTERN = Pattern.compile("^[A-Z0-9]{6,20}$");

    private final HoSoKhachRepository hoSoKhachRepository;
    private final NguoiDungRepository nguoiDungRepository;
    private final ConsentService consentService;
    private final CryptoService cryptoService;
    private final IdDocumentStorageService storageService;
    private final FileTypeDetector fileTypeDetector;
    private final FileScanner fileScanner;
    private final AuditLogService auditLogService;
    private final long maxUploadBytes;

    public HoSoKhachServiceImpl(HoSoKhachRepository hoSoKhachRepository,
                                NguoiDungRepository nguoiDungRepository,
                                ConsentService consentService,
                                CryptoService cryptoService,
                                IdDocumentStorageService storageService,
                                FileTypeDetector fileTypeDetector,
                                FileScanner fileScanner,
                                AuditLogService auditLogService,
                                @Value("${app.upload.id-document-max-bytes:5242880}") long maxUploadBytes) {
        this.hoSoKhachRepository = hoSoKhachRepository;
        this.nguoiDungRepository = nguoiDungRepository;
        this.consentService = consentService;
        this.cryptoService = cryptoService;
        this.storageService = storageService;
        this.fileTypeDetector = fileTypeDetector;
        this.fileScanner = fileScanner;
        this.auditLogService = auditLogService;
        this.maxUploadBytes = maxUploadBytes;
    }

    /* ============================ Của chính mình ============================ */

    @Override
    @Transactional(readOnly = true)
    public HoSoKhachResponse getMine() {
        String userId = SecurityUtils.requireCurrentUser().getId();
        HoSoKhach hoSo = hoSoKhachRepository.findByNguoiDung_Id(userId).orElse(null);
        // BR-LEGAL-05: xem dữ liệu định danh (của chính mình) cũng được ghi vết
        if (hoSo != null && hasIdentityData(hoSo)) {
            auditLogService.log(AuditAction.IDENTITY_VIEW, TARGET_TYPE, userId, "self");
        }
        return toResponse(hoSo, userId);
    }

    @Override
    @Transactional
    public HoSoKhachResponse updateMine(HoSoKhachUpdateRequest req) {
        String userId = SecurityUtils.requireCurrentUser().getId();
        NguoiDung user = loadUser(userId);

        String normalizedId = req.getIdNumber() == null || req.getIdNumber().isBlank()
                ? null : CryptoService.normalizeIdNumber(req.getIdNumber());

        HoSoKhach hoSo = hoSoKhachRepository.findByNguoiDung_Id(userId)
                .orElseGet(() -> HoSoKhach.builder().nguoiDung(user).build());
        IdType currentIdType = hoSo.getIdType() != null ? hoSo.getIdType() : IdType.CCCD;
        IdType newIdType = req.getIdType() != null ? req.getIdType() : currentIdType;

        // BR-LEGAL-02 / TC-UC02-02 / AF02-A (review W1-m8): "dữ liệu định danh" = số giấy tờ, ngày cấp, nơi cấp,
        // đổi loại giấy tờ (và ảnh — xem upload). Có bất kỳ trường nào mà chưa đồng ý -> 422.
        // Nhất quán với revokeConsent: đúng các trường này bị xóa khi thu hồi.
        boolean sendsIdentityData = normalizedId != null
                || req.getIdIssuedDate() != null
                || trimToNull(req.getIdIssuedPlace()) != null
                || newIdType != currentIdType;
        boolean hasConsent = consentService.hasActive(userId, ConsentType.IDENTITY_DOCUMENT);
        if (sendsIdentityData && !hasConsent && !Boolean.TRUE.equals(req.getConsentAccepted())) {
            throw new CommonException(HttpStatus.UNPROCESSABLE_ENTITY, CONSENT_REQUIRED_MESSAGE);
        }
        if (normalizedId != null) {
            validateIdNumber(newIdType, normalizedId);
        } else if (hoSo.getIdNumberEncrypted() != null && hoSo.getIdType() != newIdType) {
            throw new CommonException(HttpStatus.BAD_REQUEST, "Vui lòng nhập lại số giấy tờ khi đổi loại giấy tờ");
        }

        // Consent phải được ghi TRƯỚC khi lưu dữ liệu định danh (BR-LEGAL-02) — sau khi dữ liệu đã hợp lệ
        if (Boolean.TRUE.equals(req.getConsentAccepted()) && !hasConsent) {
            consentService.grant(user, ConsentType.IDENTITY_DOCUMENT);
        }

        List<String> changed = new ArrayList<>();
        if (hoSo.getIdType() != newIdType) {
            changed.add("idType");
            hoSo.setIdType(newIdType);
        }
        if (normalizedId != null) {
            String newHash = cryptoService.idNumberHash(normalizedId);
            if (!newHash.equals(hoSo.getIdNumberHash())) {
                // BR-LEGAL-01: chỉ lưu ciphertext AES-256-GCM + hash tra cứu
                hoSo.setIdNumberEncrypted(cryptoService.encryptString(normalizedId));
                hoSo.setIdNumberHash(newHash);
                changed.add("idNumber");
            }
        }
        setIfChanged(changed, "idIssuedDate", hoSo.getIdIssuedDate(), req.getIdIssuedDate(), hoSo::setIdIssuedDate);
        setIfChanged(changed, "idIssuedPlace", hoSo.getIdIssuedPlace(), trimToNull(req.getIdIssuedPlace()), hoSo::setIdIssuedPlace);
        setIfChanged(changed, "dateOfBirth", hoSo.getDateOfBirth(), req.getDateOfBirth(), hoSo::setDateOfBirth);
        setIfChanged(changed, "gender", hoSo.getGender(), req.getGender(), hoSo::setGender);
        setIfChanged(changed, "nationality", hoSo.getNationality(), trimToNull(req.getNationality()), hoSo::setNationality);
        setIfChanged(changed, "permanentAddress", hoSo.getPermanentAddress(), trimToNull(req.getPermanentAddress()), hoSo::setPermanentAddress);

        boolean isNew = hoSo.getId() == null;
        if (isNew || !changed.isEmpty()) {
            hoSo = hoSoKhachRepository.save(hoSo);
        }
        if (!changed.isEmpty()) {
            // BR-LEGAL-05: chỉ ghi tên trường thay đổi, không ghi giá trị
            auditLogService.log(AuditAction.IDENTITY_UPDATE, TARGET_TYPE, userId, "fields=" + changed);
        }
        return toResponse(hoSo, userId);
    }

    @Override
    @Transactional
    public ConsentResponse grantConsent(String consentType) {
        ConsentType type = parseConsentType(consentType);
        String userId = SecurityUtils.requireCurrentUser().getId();
        DongYDuLieu consent = consentService.grant(loadUser(userId), type);
        return ConsentResponse.builder()
                .consentType(consent.getConsentType())
                .granted(consent.getGranted())
                .policyVersion(consent.getPolicyVersion())
                .grantedAt(consent.getGrantedAt())
                .revokedAt(consent.getRevokedAt())
                .build();
    }

    @Override
    @Transactional
    public HoSoKhachResponse revokeConsent(String consentType) {
        ConsentType type = parseConsentType(consentType);
        String userId = SecurityUtils.requireCurrentUser().getId();
        consentService.revoke(userId, type);

        HoSoKhach hoSo = hoSoKhachRepository.findByNguoiDung_Id(userId).orElse(null);
        if (type == ConsentType.IDENTITY_DOCUMENT) {
            // Không còn cơ sở pháp lý -> xóa dữ liệu định danh của chính mình (BR-LEGAL-02)
            List<String> deleted = new ArrayList<>();
            if (hoSo != null) {
                if (hoSo.getIdNumberEncrypted() != null || hoSo.getIdNumberHash() != null) deleted.add("idNumber");
                if (hoSo.getIdIssuedDate() != null) deleted.add("idIssuedDate");
                if (hoSo.getIdIssuedPlace() != null) deleted.add("idIssuedPlace");
                String oldKey = hoSo.getIdDocumentImageUrl();
                if (oldKey != null) deleted.add("idDocument");

                hoSo.setIdNumberEncrypted(null);
                hoSo.setIdNumberHash(null);
                hoSo.setIdIssuedDate(null);
                hoSo.setIdIssuedPlace(null);
                hoSo.setIdDocumentImageUrl(null);
                hoSo.setIdDocumentMime(null);
                hoSo.setIdDocumentUploadedAt(null);
                hoSo = hoSoKhachRepository.save(hoSo);
                deleteFileAfterCommit(oldKey);
            }
            auditLogService.log(AuditAction.ID_DOCUMENT_DELETE, TARGET_TYPE, userId,
                    "reason=CONSENT_REVOKED, fields=" + deleted);
        }
        return toResponse(hoSo, userId);
    }

    @Override
    @Transactional
    public HoSoKhachResponse uploadMyDocument(MultipartFile file) {
        String userId = SecurityUtils.requireCurrentUser().getId();

        // BR-LEGAL-02: không có consent -> không nhận ảnh giấy tờ
        if (!consentService.hasActive(userId, ConsentType.IDENTITY_DOCUMENT)) {
            throw new CommonException(HttpStatus.UNPROCESSABLE_ENTITY, CONSENT_REQUIRED_MESSAGE);
        }
        if (file == null || file.isEmpty()) {
            throw new CommonException(HttpStatus.BAD_REQUEST, "Vui lòng chọn file giấy tờ");
        }
        // BR-TECH-07 / EF02-A: giới hạn 5MB
        if (file.getSize() > maxUploadBytes) {
            throw new CommonException(HttpStatus.PAYLOAD_TOO_LARGE, FILE_TOO_LARGE_MESSAGE);
        }
        byte[] plain;
        try {
            plain = file.getBytes();
        } catch (IOException e) {
            throw new CommonException(HttpStatus.BAD_REQUEST, "Không đọc được file tải lên");
        }
        byte[] encrypted;
        try {
            if (plain.length > maxUploadBytes) {
                throw new CommonException(HttpStatus.PAYLOAD_TOO_LARGE, FILE_TOO_LARGE_MESSAGE);
            }
            // BR-TECH-07 / EF02-B: MIME thực tế theo magic bytes + khớp phần mở rộng
            DetectedFileType type = fileTypeDetector.detect(plain)
                    .filter(t -> fileTypeDetector.extensionMatches(t, file.getOriginalFilename()))
                    .orElseThrow(() -> new CommonException(HttpStatus.UNSUPPORTED_MEDIA_TYPE, INVALID_FILE_TYPE_MESSAGE));

            // UC02 bước 6: quét mã độc
            FileScanner.ScanResult scan = fileScanner.scan(plain, type.getMimeType());
            if (scan == null || !scan.clean()) {
                log.warn("File giấy tờ bị từ chối bởi trình quét, user={}", userId);
                throw new CommonException(HttpStatus.UNPROCESSABLE_ENTITY, "File không an toàn, vui lòng chọn file khác");
            }

            // BR-LEGAL-01: mã hóa AES-256-GCM trước khi ghi xuống đĩa
            encrypted = cryptoService.encrypt(plain);

            NguoiDung user = loadUser(userId);
            HoSoKhach hoSo = hoSoKhachRepository.findByNguoiDung_Id(userId)
                    .orElseGet(() -> HoSoKhach.builder().nguoiDung(user).build());
            String oldKey = hoSo.getIdDocumentImageUrl();

            String newKey = storageService.store(encrypted);
            deleteFileOnRollback(newKey);

            hoSo.setIdDocumentImageUrl(newKey);
            hoSo.setIdDocumentMime(type.getMimeType());
            hoSo.setIdDocumentUploadedAt(LocalDateTime.now());
            hoSo = hoSoKhachRepository.save(hoSo);

            deleteFileAfterCommit(oldKey);

            // BR-LEGAL-05
            auditLogService.log(AuditAction.ID_DOCUMENT_UPLOAD, TARGET_TYPE, userId,
                    "mime=" + type.getMimeType() + ", size=" + plain.length + ", replaced=" + (oldKey != null));
            return toResponse(hoSo, userId);
        } finally {
            CryptoService.wipe(plain);
        }
    }

    @Override
    @Transactional(readOnly = true)
    public HoSoGiayToFile downloadMyDocument() {
        String userId = SecurityUtils.requireCurrentUser().getId();
        return readDocument(userId, "self");
    }

    /* ============================ Nhân viên ============================ */

    @Override
    @Transactional(readOnly = true)
    public HoSoKhachResponse getForStaff(String nguoiDungId) {
        requireGuestAccount(nguoiDungId);
        HoSoKhach hoSo = hoSoKhachRepository.findByNguoiDung_Id(nguoiDungId).orElse(null);
        // BR-LEGAL-05: nhân viên xem dữ liệu định danh
        auditLogService.log(AuditAction.IDENTITY_VIEW, TARGET_TYPE, nguoiDungId, "staff");
        // BR-LEGAL-06: luôn che số giấy tờ
        return toResponse(hoSo, nguoiDungId);
    }

    @Override
    @Transactional(readOnly = true)
    public HoSoGiayToFile downloadForStaff(String nguoiDungId) {
        requireGuestAccount(nguoiDungId);
        return readDocument(nguoiDungId, "staff");
    }

    /* ============================ Helper ============================ */

    private HoSoGiayToFile readDocument(String userId, String viewer) {
        HoSoKhach hoSo = hoSoKhachRepository.findByNguoiDung_Id(userId).orElse(null);
        if (hoSo == null || hoSo.getIdDocumentImageUrl() == null) {
            throw new CommonException(HttpStatus.NOT_FOUND, "Chưa có ảnh giấy tờ");
        }
        byte[] encrypted = storageService.read(hoSo.getIdDocumentImageUrl());
        byte[] plain = cryptoService.decrypt(encrypted);
        DetectedFileType type = DetectedFileType.fromMime(hoSo.getIdDocumentMime())
                .or(() -> fileTypeDetector.detect(plain))
                .orElse(null);
        // BR-LEGAL-05: ghi vết mọi lần xem ảnh giấy tờ
        auditLogService.log(AuditAction.ID_DOCUMENT_VIEW, TARGET_TYPE, userId, viewer);
        return new HoSoGiayToFile(plain,
                type != null ? type.getMimeType() : "application/octet-stream",
                type != null ? type.getDefaultExtension() : "bin");
    }

    private HoSoKhachResponse toResponse(HoSoKhach hoSo, String userId) {
        Optional<DongYDuLieu> consent = consentService.findActive(userId, ConsentType.IDENTITY_DOCUMENT);
        HoSoKhachResponse.HoSoKhachResponseBuilder b = HoSoKhachResponse.builder()
                .hasIdDocument(hoSo != null && hoSo.getIdDocumentImageUrl() != null)
                .identityConsentGranted(consent.isPresent())
                .identityConsentAt(consent.map(DongYDuLieu::getGrantedAt).orElse(null));
        if (hoSo == null) {
            return b.build();
        }
        return b.idType(hoSo.getIdType())
                .idNumberMasked(maskStored(hoSo.getIdNumberEncrypted()))
                .idIssuedDate(hoSo.getIdIssuedDate())
                .idIssuedPlace(hoSo.getIdIssuedPlace())
                .dateOfBirth(hoSo.getDateOfBirth())
                .gender(hoSo.getGender())
                .nationality(hoSo.getNationality())
                .permanentAddress(hoSo.getPermanentAddress())
                .idDocumentMime(hoSo.getIdDocumentMime())
                .idDocumentUploadedAt(hoSo.getIdDocumentUploadedAt())
                .build();
    }

    /** BR-LEGAL-06: giải mã trong bộ nhớ chỉ để lấy 4 ký tự cuối, không trả plaintext. */
    private String maskStored(byte[] encrypted) {
        if (encrypted == null) return null;
        if (!CryptoService.isEncrypted(encrypted)) {
            return "****";
        }
        try {
            return CryptoService.mask(cryptoService.decryptToString(encrypted));
        } catch (IllegalStateException e) {
            log.error("Không giải mã được số giấy tờ (sai khóa hoặc dữ liệu bị sửa)");
            return "****";
        }
    }

    /**
     * Review s4 / BR-LEGAL-06 (least privilege): API nhân viên chỉ áp dụng cho tài khoản KHÁCH (GUEST);
     * id của nhân viên/ADMIN khác -> 404 (không để lộ hồ sơ đồng nghiệp, không phân biệt "tồn tại nhưng cấm").
     */
    private void requireGuestAccount(String nguoiDungId) {
        NguoiDung target = nguoiDungRepository.findById(nguoiDungId).orElse(null);
        boolean isGuest = target != null && target.getRoles() != null
                && target.getRoles().stream().anyMatch(r -> "GUEST".equals(r.getCode()));
        if (!isGuest) {
            throw new CommonException(HttpStatus.NOT_FOUND, "Không tìm thấy khách hàng");
        }
    }

    private static boolean hasIdentityData(HoSoKhach h) {
        return h.getIdNumberEncrypted() != null || h.getIdDocumentImageUrl() != null;
    }

    private NguoiDung loadUser(String userId) {
        return nguoiDungRepository.findById(userId)
                .orElseThrow(() -> new CommonException(HttpStatus.NOT_FOUND, "Không tìm thấy người dùng"));
    }

    static void validateIdNumber(IdType type, String normalized) {
        switch (type) {
            case CCCD -> {
                if (!CCCD_PATTERN.matcher(normalized).matches()) {
                    throw new CommonException(HttpStatus.BAD_REQUEST, "Số CCCD phải gồm đúng 12 chữ số");
                }
            }
            case PASSPORT -> {
                if (!PASSPORT_PATTERN.matcher(normalized).matches()) {
                    throw new CommonException(HttpStatus.BAD_REQUEST, "Số hộ chiếu phải gồm 6–9 ký tự chữ/số");
                }
            }
            default -> {
                if (!OTHER_ID_PATTERN.matcher(normalized).matches()) {
                    throw new CommonException(HttpStatus.BAD_REQUEST, "Số giấy tờ phải gồm 6–20 ký tự chữ/số");
                }
            }
        }
    }

    private static ConsentType parseConsentType(String raw) {
        if (raw == null) {
            throw new CommonException(HttpStatus.BAD_REQUEST, "Loại đồng ý không hợp lệ");
        }
        try {
            return ConsentType.valueOf(raw.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw new CommonException(HttpStatus.BAD_REQUEST, "Loại đồng ý không hợp lệ");
        }
    }

    private static String trimToNull(String s) {
        if (s == null) return null;
        String t = s.trim();
        return t.isEmpty() ? null : t;
    }

    private static <T> void setIfChanged(List<String> changed, String field, T oldVal, T newVal,
                                         java.util.function.Consumer<T> setter) {
        if (!Objects.equals(oldVal, newVal)) {
            setter.accept(newVal);
            changed.add(field);
        }
    }

    /** Xóa file cũ chỉ khi transaction commit thành công (tránh mất ảnh nếu DB rollback). */
    private void deleteFileAfterCommit(String key) {
        if (key == null) return;
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    storageService.delete(key);
                }
            });
        } else {
            storageService.delete(key);
        }
    }

    /** File mới đã ghi nhưng DB rollback -> dọn file mồ côi. */
    private void deleteFileOnRollback(String key) {
        if (key == null || !TransactionSynchronizationManager.isSynchronizationActive()) return;
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCompletion(int status) {
                if (status != STATUS_COMMITTED) {
                    storageService.delete(key);
                }
            }
        });
    }
}
