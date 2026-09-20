package com.dev.backend.service.entities;

import com.dev.backend.constant.enums.BookingStatus;
import com.dev.backend.constant.enums.ReviewTargetType;
import com.dev.backend.dto.request.DanhGiaRequest;
import com.dev.backend.dto.request.ModerateReviewRequest;
import com.dev.backend.dto.response.BaseResponse;
import com.dev.backend.entity.DanhGia;
import com.dev.backend.entity.DatTour;
import com.dev.backend.entity.NguoiDung;
import com.dev.backend.exception.customize.CommonException;
import com.dev.backend.repository.DanhGiaRepository;
import com.dev.backend.repository.DatTourRepository;
import com.dev.backend.repository.NguoiDungRepository;
import com.dev.backend.service.impl.BaseServiceImpl;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import java.time.LocalDateTime;

@Service
public class DanhGiaService extends BaseServiceImpl<DanhGia, String> {

    private final DanhGiaRepository danhGiaRepository;
    private final DatTourRepository datTourRepository;
    private final NguoiDungRepository nguoiDungRepository;

    @PersistenceContext
    private EntityManager entityManager;

    public DanhGiaService(DanhGiaRepository danhGiaRepository, DatTourRepository datTourRepository, NguoiDungRepository nguoiDungRepository) {
        super(danhGiaRepository);
        this.danhGiaRepository = danhGiaRepository;
        this.datTourRepository = datTourRepository;
        this.nguoiDungRepository = nguoiDungRepository;
    }

    @Override
    protected EntityManager getEntityManager() {
        return entityManager;
    }

    @Transactional
    public BaseResponse<DanhGia> submitReview(DanhGiaRequest request) {
        String username = SecurityContextHolder.getContext().getAuthentication().getName();
        NguoiDung user = nguoiDungRepository.findByEmail(username)
                .orElseThrow(() -> new CommonException(HttpStatus.UNAUTHORIZED, "Không tìm thấy người dùng"));

        DatTour datTour = datTourRepository.findByIdAndStatus(request.getTargetId(), BookingStatus.COMPLETED)
                .orElseThrow(() -> new CommonException(HttpStatus.BAD_REQUEST, "Tour không hợp lệ hoặc chưa hoàn thành"));

        if (!datTour.getNguoiDung().getId().equals(user.getId())) {
            throw new CommonException(HttpStatus.FORBIDDEN, "Bạn không có quyền đánh giá tour này");
        }

        DanhGia danhGia = DanhGia.builder()
                .nguoiDung(user)
                .targetType(ReviewTargetType.TOUR)
                .targetId(request.getTargetId())
                .rating(request.getRating())
                .comment(request.getComment())
                .isVisible(true)
                .build();

        danhGia = danhGiaRepository.save(danhGia);

        return BaseResponse.<DanhGia>builder()
                .code(201)
                .msg("Gửi đánh giá thành công")
                .data(danhGia)
                .build();
    }

    @Transactional
    public BaseResponse<DanhGia> moderateReview(String id, ModerateReviewRequest request) {
        String username = SecurityContextHolder.getContext().getAuthentication().getName();
        NguoiDung admin = nguoiDungRepository.findByEmail(username)
                .orElseThrow(() -> new CommonException(HttpStatus.UNAUTHORIZED, "Không tìm thấy người dùng"));

        DanhGia danhGia = danhGiaRepository.findById(id)
                .orElseThrow(() -> new CommonException(HttpStatus.NOT_FOUND, "Không tìm thấy đánh giá"));

        danhGia.setIsVisible(request.getIsVisible());
        danhGia.setModeratedBy(admin);
        danhGia.setModeratedAt(LocalDateTime.now());

        danhGia = danhGiaRepository.save(danhGia);

        return BaseResponse.<DanhGia>builder()
                .code(200)
                .msg("Kiểm duyệt đánh giá thành công")
                .data(danhGia)
                .build();
    }
}
