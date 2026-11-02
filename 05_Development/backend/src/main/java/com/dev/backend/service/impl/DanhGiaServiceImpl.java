package com.dev.backend.service.impl;

import com.dev.backend.constant.enums.BookingStatus;
import com.dev.backend.constant.enums.DepartureStatus;
import com.dev.backend.constant.enums.ReviewTargetType;
import com.dev.backend.constant.enums.UserStatus;
import com.dev.backend.dto.request.CapNhatDanhGiaRequest;
import com.dev.backend.dto.request.DanhGiaRequest;
import com.dev.backend.dto.response.BaseResponsePaging;
import com.dev.backend.dto.response.DanhGiaResponse;
import com.dev.backend.entity.*;
import com.dev.backend.exception.customize.CommonException;
import com.dev.backend.repository.DanhGiaRepository;
import com.dev.backend.repository.DatTourRepository;
import com.dev.backend.repository.NguoiDungRepository;
import com.dev.backend.repository.NhatKyThongBaoRepository;
import com.dev.backend.service.DanhGiaService;
import com.dev.backend.util.JsonPayloadBuilder;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class DanhGiaServiceImpl implements DanhGiaService {

    public static final String STATUS_PENDING = "PENDING_MODERATION";
    public static final String STATUS_APPROVED = "APPROVED";
    public static final String STATUS_HIDDEN = "HIDDEN";
    private static final Set<String> STATUSES = Set.of(STATUS_PENDING, STATUS_APPROVED, STATUS_HIDDEN);

    private static final ZoneId VN_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
    /** BR-BIZ-38: thời hạn gửi review — 30 ngày sau ngày tour. */
    private static final int REVIEW_WINDOW_DAYS = 30;
    private static final int MAX_PAGE_SIZE = 50;

    private final DanhGiaRepository danhGiaRepository;
    private final DatTourRepository datTourRepository;
    private final NguoiDungRepository nguoiDungRepository;
    private final NhatKyThongBaoRepository nhatKyThongBaoRepository;

    // ─────────────────────────────────────────────────────────────────────
    // UC18: Gửi Đánh giá
    // ─────────────────────────────────────────────────────────────────────

    @Override
    @Transactional
    public DanhGiaResponse guiDanhGia(DanhGiaRequest request, String username) {
        NguoiDung nguoiDung = findUser(username);
        DatTour datTour = datTourRepository.findById(request.getDatTourId())
                .orElseThrow(() -> error(HttpStatus.NOT_FOUND, "Không tìm thấy booking tour"));

        if (datTour.getNguoiDung() == null || !datTour.getNguoiDung().getId().equals(nguoiDung.getId())) {
            throw error(HttpStatus.FORBIDDEN, "Bạn không có quyền đánh giá booking này");
        }

        // BR-BIZ-35: chỉ đánh giá sau khi tour hoàn thành — khách có mặt (COMPLETED)
        // và HDV đã kết thúc tour (chuyến đi COMPLETED, UC17)
        if (datTour.getStatus() != BookingStatus.COMPLETED
                || datTour.getLichKhoiHanh().getStatus() != DepartureStatus.COMPLETED) {
            throw error(HttpStatus.BAD_REQUEST, "Bạn chỉ có thể đánh giá sau khi tour đã hoàn thành");
        }

        // BR-BIZ-38: trong vòng 30 ngày kể từ ngày tour
        LocalDate deadline = datTour.getLichKhoiHanh().getDepartureDate().plusDays(REVIEW_WINDOW_DAYS);
        if (LocalDate.now(VN_ZONE).isAfter(deadline)) {
            throw error(HttpStatus.BAD_REQUEST,
                    "Đã hết thời hạn gửi đánh giá (tối đa " + REVIEW_WINDOW_DAYS + " ngày sau ngày tour)");
        }

        // BR-BIZ-36: mỗi booking chỉ 1 review
        if (danhGiaRepository.existsByTargetTypeAndTargetIdAndNguoiDung_Id(
                ReviewTargetType.TOUR, datTour.getId(), nguoiDung.getId())) {
            throw error(HttpStatus.CONFLICT, "Bạn đã gửi đánh giá cho booking tour này rồi");
        }

        String comment = request.getComment() != null && !request.getComment().isBlank()
                ? request.getComment().trim() : null;

        // BR-BIZ-37: review mới chờ Admin duyệt, chưa hiển thị public
        DanhGia danhGia = danhGiaRepository.save(DanhGia.builder()
                .nguoiDung(nguoiDung)
                .targetType(ReviewTargetType.TOUR)
                .targetId(datTour.getId())
                .rating(request.getRating())
                .comment(comment)
                .isVisible(false)
                .build());

        notifyModerators(danhGia, datTour);
        log.info("Review mới chờ duyệt: datTourId={}, user={}, rating={}",
                datTour.getId(), username, request.getRating());
        return toResponse(danhGia, datTour, true);
    }

    /**
     * UC18 — Khách chỉnh sửa đánh giá đã gửi.
     *
     * @trace UC18 | BR-BIZ-37, BR-BIZ-38
     */
    @Override
    @Transactional
    public DanhGiaResponse suaDanhGia(String danhGiaId, CapNhatDanhGiaRequest request, String username) {
        NguoiDung nguoiDung = findUser(username);
        DanhGia danhGia = danhGiaRepository.findById(danhGiaId)
                .orElseThrow(() -> error(HttpStatus.NOT_FOUND, "Không tìm thấy đánh giá"));

        if (!danhGia.getNguoiDung().getId().equals(nguoiDung.getId())) {
            throw error(HttpStatus.FORBIDDEN, "Bạn không có quyền chỉnh sửa đánh giá này");
        }

        DatTour datTour = datTourRepository.findById(danhGia.getTargetId())
                .orElseThrow(() -> error(HttpStatus.NOT_FOUND, "Không tìm thấy booking tour tương ứng"));

        // [BR-BIZ-38] Trong vòng 30 ngày kể từ ngày tour
        LocalDate deadline = datTour.getLichKhoiHanh().getDepartureDate().plusDays(REVIEW_WINDOW_DAYS);
        if (LocalDate.now(VN_ZONE).isAfter(deadline)) {
            throw error(HttpStatus.BAD_REQUEST,
                    "Đã hết thời hạn chỉnh sửa đánh giá (tối đa " + REVIEW_WINDOW_DAYS + " ngày sau ngày tour)");
        }

        String comment = request.getComment() != null && !request.getComment().isBlank()
                ? request.getComment().trim() : null;

        // [BR-BIZ-37] Review sửa lại được chuyển về chờ duyệt, chưa hiển thị public
        danhGia.setRating(request.getRating());
        danhGia.setComment(comment);
        danhGia.setIsVisible(false);
        danhGia.setModeratedBy(null);
        danhGia.setModeratedAt(null);
        danhGiaRepository.save(danhGia);

        notifyModerators(danhGia, datTour);
        log.info("Khách chỉnh sửa review: id={}, datTourId={}, user={}, rating={}",
                danhGiaId, datTour.getId(), username, request.getRating());
        return toResponse(danhGia, datTour, true);
    }

    /**
     * UC18/UC19 — Khách xóa đánh giá của chính mình (hoặc Admin/Manager xóa).
     *
     * @trace UC18, UC19
     */
    @Override
    @Transactional
    public void xoaDanhGia(String danhGiaId, String username) {
        NguoiDung nguoiDung = findUser(username);
        DanhGia danhGia = danhGiaRepository.findById(danhGiaId)
                .orElseThrow(() -> error(HttpStatus.NOT_FOUND, "Không tìm thấy đánh giá"));

        boolean isOwner = danhGia.getNguoiDung().getId().equals(nguoiDung.getId());
        boolean isStaff = nguoiDung.getRoles() != null && nguoiDung.getRoles().stream()
                .anyMatch(r -> "ADMIN".equals(r.getCode()) || "MANAGER".equals(r.getCode()));

        if (!isOwner && !isStaff) {
            throw error(HttpStatus.FORBIDDEN, "Bạn không có quyền xóa đánh giá này");
        }

        danhGiaRepository.delete(danhGia);
        log.info("Xóa đánh giá: id={}, người thực hiện={}", danhGiaId, username);
    }

    @Override
    @Transactional(readOnly = true)
    public BaseResponsePaging<DanhGiaResponse> getDanhGiaTour(String tourId, int page, int size) {
        int safePage = Math.max(page, 0);
        int safeSize = Math.min(Math.max(size, 1), MAX_PAGE_SIZE);
        Page<DanhGia> result = danhGiaRepository.findPublicTourReviews(tourId, PageRequest.of(safePage, safeSize));
        return toPage(result, safePage, safeSize, false);
    }

    // ─────────────────────────────────────────────────────────────────────
    // UC19: Kiểm duyệt Đánh giá
    // ─────────────────────────────────────────────────────────────────────

    @Override
    @Transactional(readOnly = true)
    public BaseResponsePaging<DanhGiaResponse> getDanhSachAdmin(String status, int page, int size) {
        String filter = status != null && !status.isBlank() ? status.trim().toUpperCase() : null;
        if (filter != null && !STATUSES.contains(filter)) {
            throw error(HttpStatus.BAD_REQUEST, "Trạng thái đánh giá không hợp lệ: " + status);
        }
        int safePage = Math.max(page, 0);
        int safeSize = Math.min(Math.max(size, 1), MAX_PAGE_SIZE);
        Page<DanhGia> result = danhGiaRepository.findTourReviewsForAdmin(filter, PageRequest.of(safePage, safeSize));
        return toPage(result, safePage, safeSize, true);
    }

    @Override
    @Transactional
    public DanhGiaResponse duyetDanhGia(String danhGiaId, boolean approved, String moderatorUsername) {
        DanhGia danhGia = danhGiaRepository.findById(danhGiaId)
                .orElseThrow(() -> error(HttpStatus.NOT_FOUND, "Không tìm thấy đánh giá"));
        NguoiDung moderator = findUser(moderatorUsername);

        danhGia.setIsVisible(approved);
        danhGia.setModeratedBy(moderator);
        danhGia.setModeratedAt(LocalDateTime.now(VN_ZONE));
        danhGiaRepository.save(danhGia);

        log.info("Review {} {} bởi {}", danhGiaId, approved ? STATUS_APPROVED : STATUS_HIDDEN, moderatorUsername);
        DatTour datTour = datTourRepository.findById(danhGia.getTargetId()).orElse(null);
        return toResponse(danhGia, datTour, true);
    }

    // ─────────────────────────────────────────────────────────────────────
    // Private helpers
    // ─────────────────────────────────────────────────────────────────────

    /** UC18 bước 6: báo cho Admin/Manager có review mới cần kiểm duyệt (UC19). */
    private void notifyModerators(DanhGia danhGia, DatTour datTour) {
        String tourName = datTour.getLichKhoiHanh().getTour().getName();
        String payload = JsonPayloadBuilder.create()
                .putAsText("danhGiaId", danhGia.getId())
                .put("bookingCode", datTour.getBookingCode())
                .put("tourName", tourName)
                .putNumber("rating", danhGia.getRating())
                .build();
        for (String role : new String[]{"ADMIN", "MANAGER"}) {
            for (NguoiDung moderator : nguoiDungRepository.findByRoleCodeAndStatus(role, UserStatus.ACTIVE)) {
                nhatKyThongBaoRepository.save(NhatKyThongBao.builder()
                        .channel("EMAIL")
                        .templateCode("REVIEW_PENDING_MODERATION")
                        .recipient(moderator.getEmail())
                        .subject(truncate("Đánh giá mới cần kiểm duyệt - " + tourName, 200))
                        .payload(payload)
                        .status("QUEUED")
                        .build());
            }
        }
    }

    private BaseResponsePaging<DanhGiaResponse> toPage(Page<DanhGia> result, int page, int size, boolean admin) {
        Set<String> datTourIds = result.getContent().stream().map(DanhGia::getTargetId).collect(Collectors.toSet());
        Map<String, DatTour> bookings = datTourRepository.findAllById(datTourIds).stream()
                .collect(Collectors.toMap(DatTour::getId, Function.identity()));
        return BaseResponsePaging.<DanhGiaResponse>builder()
                .data(result.getContent().stream()
                        .map(dg -> toResponse(dg, bookings.get(dg.getTargetId()), admin))
                        .toList())
                .page(page)
                .size(size)
                .total(result.getTotalElements())
                .build();
    }

    private DanhGiaResponse toResponse(DanhGia dg, DatTour datTour, boolean admin) {
        NguoiDung reviewer = dg.getNguoiDung();
        DanhGiaResponse.DanhGiaResponseBuilder b = DanhGiaResponse.builder()
                .id(dg.getId())
                .datTourId(dg.getTargetId())
                .reviewerName(reviewer != null ? reviewer.getFullName() : "Khách ẩn danh")
                .rating(dg.getRating())
                .comment(dg.getComment())
                .status(statusOf(dg))
                .isVisible(dg.getIsVisible())
                .createdAt(dg.getCreatedAt());

        if (datTour != null) {
            LichKhoiHanhTour lich = datTour.getLichKhoiHanh();
            b.tourId(lich.getTour().getId())
                    .tourName(lich.getTour().getName())
                    .tourCode(lich.getTour().getCode())
                    .departureDate(lich.getDepartureDate());
            if (admin) b.bookingCode(datTour.getBookingCode());
        }
        if (admin) {
            b.reviewerEmail(reviewer != null ? reviewer.getEmail() : null)
                    .moderatedByName(dg.getModeratedBy() != null ? dg.getModeratedBy().getFullName() : null)
                    .moderatedAt(dg.getModeratedAt());
        }
        return b.build();
    }

    static String statusOf(DanhGia dg) {
        if (Boolean.TRUE.equals(dg.getIsVisible())) return STATUS_APPROVED;
        return dg.getModeratedAt() == null ? STATUS_PENDING : STATUS_HIDDEN;
    }

    private NguoiDung findUser(String email) {
        return nguoiDungRepository.findByEmail(email)
                .orElseThrow(() -> error(HttpStatus.UNAUTHORIZED, "Người dùng không tồn tại"));
    }

    private static CommonException error(HttpStatus status, String message) {
        CommonException ex = new CommonException(message);
        ex.setHttpStatus(status);
        return ex;
    }

    private static String truncate(String value, int max) {
        return value.length() <= max ? value : value.substring(0, max);
    }
}
