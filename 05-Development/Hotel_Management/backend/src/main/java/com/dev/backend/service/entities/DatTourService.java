package com.dev.backend.service.entities;

import com.dev.backend.constant.enums.BookingStatus;
import com.dev.backend.dto.request.DatTourRequest;
import com.dev.backend.dto.response.BaseResponse;
import com.dev.backend.dto.response.ManifestProjection;
import com.dev.backend.entity.DatPhong;
import com.dev.backend.entity.DatTour;
import com.dev.backend.entity.LichKhoiHanhTour;
import com.dev.backend.entity.NguoiDung;
import com.dev.backend.exception.customize.CommonException;
import com.dev.backend.repository.DatTourRepository;
import com.dev.backend.repository.LichKhoiHanhTourRepository;
import com.dev.backend.repository.NguoiDungRepository;
import com.dev.backend.service.impl.BaseServiceImpl;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@Service
public class DatTourService extends BaseServiceImpl<DatTour, String> {

    private final DatTourRepository datTourRepository;
    private final LichKhoiHanhTourRepository lichKhoiHanhTourRepository;
    private final NguoiDungRepository nguoiDungRepository;

    @PersistenceContext
    private EntityManager entityManager;

    public DatTourService(DatTourRepository datTourRepository, LichKhoiHanhTourRepository lichKhoiHanhTourRepository, NguoiDungRepository nguoiDungRepository) {
        super(datTourRepository);
        this.datTourRepository = datTourRepository;
        this.lichKhoiHanhTourRepository = lichKhoiHanhTourRepository;
        this.nguoiDungRepository = nguoiDungRepository;
    }

    @Override
    protected EntityManager getEntityManager() {
        return entityManager;
    }

    @Transactional
    public BaseResponse<DatTour> bookTour(DatTourRequest request) {
        String username = SecurityContextHolder.getContext().getAuthentication().getName();
        NguoiDung user = nguoiDungRepository.findByEmail(username)
                .orElseThrow(() -> new CommonException(HttpStatus.UNAUTHORIZED, "Không tìm thấy người dùng"));

        LichKhoiHanhTour lichKhoiHanh = lichKhoiHanhTourRepository.findById(request.getLichKhoiHanhId())
                .orElseThrow(() -> new CommonException(HttpStatus.NOT_FOUND, "Không tìm thấy lịch khởi hành"));

        // Kiểm tra logic capacity và đặt tour bằng SP (sẽ ném exception từ SP nếu lỗi hoặc không đủ slot)
        try {
            lichKhoiHanhTourRepository.callSpGiuChoTour(request.getLichKhoiHanhId(), request.getNumParticipants());
        } catch (Exception e) {
            throw new CommonException(HttpStatus.BAD_REQUEST, "Không thể giữ chỗ: " + e.getMessage());
        }

        DatPhong datPhong = null;
        if (Boolean.TRUE.equals(request.getChargeToRoom())) {
            if (request.getDatPhongId() == null) {
                throw new CommonException(HttpStatus.BAD_REQUEST, "Cần cung cấp mã đặt phòng để tính phí vào phòng");
            }
            datPhong = entityManager.getReference(DatPhong.class, request.getDatPhongId());
        }

        BigDecimal unitPrice = lichKhoiHanh.getTour().getPricePerPerson();
        BigDecimal totalAmount = unitPrice.multiply(BigDecimal.valueOf(request.getNumParticipants()));

        DatTour booking = DatTour.builder()
                .bookingCode("BK-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase())
                .lichKhoiHanh(lichKhoiHanh)
                .nguoiDung(user)
                .datPhong(datPhong)
                .contactName(request.getContactName())
                .contactPhone(request.getContactPhone())
                .numParticipants(request.getNumParticipants())
                .unitPrice(unitPrice)
                // totalAmount is Generated so we might not need to set it, but good to have
                .chargeToRoom(request.getChargeToRoom())
                .status(BookingStatus.CONFIRMED)
                .build();

        booking = datTourRepository.save(booking);

        return BaseResponse.<DatTour>builder()
                .code(201)
                .msg("Đặt tour thành công")
                .data(booking)
                .build();
    }

    @Transactional(readOnly = true)
    public BaseResponse<List<ManifestProjection>> getTourManifest(LocalDate date) {
        String username = SecurityContextHolder.getContext().getAuthentication().getName();
        NguoiDung guide = nguoiDungRepository.findByEmail(username)
                .orElseThrow(() -> new CommonException(HttpStatus.UNAUTHORIZED, "Không tìm thấy HDV"));

        List<ManifestProjection> manifest = lichKhoiHanhTourRepository.getManifestForGuide(guide.getId(), date);

        return BaseResponse.<List<ManifestProjection>>builder()
                .code(200)
                .msg("Lấy danh sách thành công")
                .data(manifest)
                .build();
    }
}
