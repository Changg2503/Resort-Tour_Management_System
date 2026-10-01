package com.dev.backend.service;

import com.dev.backend.dto.request.HoSoKhachUpdateRequest;
import com.dev.backend.dto.response.ConsentResponse;
import com.dev.backend.dto.response.HoSoGiayToFile;
import com.dev.backend.dto.response.HoSoKhachResponse;
import org.springframework.web.multipart.MultipartFile;

/**
 * UC02 — Quản lý hồ sơ & giấy tờ định danh (CCCD/Hộ chiếu).
 * Các hàm "Mine" luôn lấy danh tính từ SecurityContext (chống IDOR).
 */
public interface HoSoKhachService {

    String CONSENT_REQUIRED_MESSAGE = "Bạn cần đồng ý cho phép xử lý dữ liệu định danh (NĐ 356/2025)";
    String FILE_TOO_LARGE_MESSAGE = "File quá lớn, tối đa 5MB";
    String INVALID_FILE_TYPE_MESSAGE = "Định dạng file không hợp lệ, chỉ chấp nhận JPG, PNG, WEBP, PDF";

    HoSoKhachResponse getMine();

    HoSoKhachResponse updateMine(HoSoKhachUpdateRequest request);

    ConsentResponse grantConsent(String consentType);

    /** Thu hồi consent; với IDENTITY_DOCUMENT xóa luôn dữ liệu định danh + file ảnh. */
    HoSoKhachResponse revokeConsent(String consentType);

    HoSoKhachResponse uploadMyDocument(MultipartFile file);

    HoSoGiayToFile downloadMyDocument();

    /** Nhân viên xem hồ sơ khách — số giấy tờ đã che (BR-LEGAL-06). */
    HoSoKhachResponse getForStaff(String nguoiDungId);

    /** Lễ tân/Admin xem ảnh giấy tờ để đối chiếu khi check-in. */
    HoSoGiayToFile downloadForStaff(String nguoiDungId);
}
