package com.dev.backend.repository;

import com.dev.backend.constant.enums.PaymentScope;
import com.dev.backend.constant.enums.PaymentStatus;
import com.dev.backend.entity.ThanhToan;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface ThanhToanRepository extends JpaRepository<ThanhToan, String> {

    Optional<ThanhToan> findByPaymentCode(String paymentCode);

    /** Khóa dòng khi xác nhận / hết hạn — webhook, nút "Tôi đã chuyển khoản" và job không giẫm lên nhau. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select t from ThanhToan t where t.paymentCode = :code")
    Optional<ThanhToan> lockByPaymentCode(@Param("code") String code);

    /** Chống xử lý trùng khi SePay gửi lại cùng một giao dịch. */
    boolean existsByGatewayTxnId(String gatewayTxnId);

    Optional<ThanhToan> findFirstByDatPhong_IdAndStatusOrderByCreatedAtDesc(String datPhongId, PaymentStatus status);

    Optional<ThanhToan> findFirstByDatTour_IdAndStatusOrderByCreatedAtDesc(String datTourId, PaymentStatus status);

    boolean existsByDatTour_IdAndStatus(String datTourId, PaymentStatus status);

    /** Hóa đơn phiên bàn: thanh_toan neo vào một KOT của phiên (bảng chỉ có don_mon_id). */
    List<ThanhToan> findByPaymentScopeAndDonMon_DatBan_IdOrderByCreatedAtDesc(PaymentScope paymentScope, String datBanId);

    /** PAY-03: yêu cầu thanh toán quá hạn giữ chỗ. */
    List<ThanhToan> findByStatusAndCreatedAtBefore(PaymentStatus status, LocalDateTime before);

    /**
     * @trace UC08 | PAY-02, PAY-07
     * Khi đơn phòng đã được thanh toán tại quầy hoặc huỷ, huỷ bỏ các phiên thanh toán INITIATED cũ.
     */
    @Modifying
    @Query("UPDATE ThanhToan t SET t.status = com.dev.backend.constant.enums.PaymentStatus.CANCELLED WHERE t.datPhong.id = :datPhongId AND t.status = com.dev.backend.constant.enums.PaymentStatus.INITIATED")
    int cancelPendingPaymentsOfBooking(@Param("datPhongId") String datPhongId);
}
