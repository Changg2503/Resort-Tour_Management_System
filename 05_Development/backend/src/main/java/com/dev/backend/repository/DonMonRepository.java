package com.dev.backend.repository;

import com.dev.backend.constant.enums.OrderStatus;
import com.dev.backend.constant.enums.OrderType;
import com.dev.backend.entity.DonMon;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface DonMonRepository extends JpaRepository<DonMon, String> {
    boolean existsByOrderCode(String orderCode);

    List<DonMon> findAllByOrderByOrderedAtDesc();

    List<DonMon> findByStatusOrderByOrderedAtDesc(OrderStatus status);

    @Query(value = """
            SELECT d FROM DonMon d
            LEFT JOIN d.banAn ba
            LEFT JOIN d.datPhong dp
            WHERE (:status IS NULL OR d.status = :status)
              AND (:orderType IS NULL OR d.orderType = :orderType)
              AND (:keyword IS NULL
                   OR LOWER(d.id) LIKE LOWER(CONCAT('%', :keyword, '%'))
                   OR LOWER(d.orderCode) LIKE LOWER(CONCAT('%', :keyword, '%'))
                   OR LOWER(ba.tableNumber) LIKE LOWER(CONCAT('%', :keyword, '%'))
                   OR LOWER(ba.zone) LIKE LOWER(CONCAT('%', :keyword, '%'))
                   OR LOWER(dp.bookingCode) LIKE LOWER(CONCAT('%', :keyword, '%'))
                   OR LOWER(d.note) LIKE LOWER(CONCAT('%', :keyword, '%'))
                   OR EXISTS (
                       SELECT 1 FROM ChiTietDonMon ctdm
                       JOIN ctdm.monAn monAn
                       WHERE ctdm.donMon = d
                         AND LOWER(monAn.name) LIKE LOWER(CONCAT('%', :keyword, '%'))
                   )
                   OR EXISTS (
                       SELECT 1 FROM ChiTietDatPhong ctdp
                       JOIN ctdp.phong p
                       WHERE ctdp.datPhong = dp
                         AND LOWER(p.roomNumber) LIKE LOWER(CONCAT('%', :keyword, '%'))
                   ))
            ORDER BY d.orderedAt DESC, d.id DESC
            """,
            countQuery = """
            SELECT COUNT(d) FROM DonMon d
            LEFT JOIN d.banAn ba
            LEFT JOIN d.datPhong dp
            WHERE (:status IS NULL OR d.status = :status)
              AND (:orderType IS NULL OR d.orderType = :orderType)
              AND (:keyword IS NULL
                   OR LOWER(d.id) LIKE LOWER(CONCAT('%', :keyword, '%'))
                   OR LOWER(d.orderCode) LIKE LOWER(CONCAT('%', :keyword, '%'))
                   OR LOWER(ba.tableNumber) LIKE LOWER(CONCAT('%', :keyword, '%'))
                   OR LOWER(ba.zone) LIKE LOWER(CONCAT('%', :keyword, '%'))
                   OR LOWER(dp.bookingCode) LIKE LOWER(CONCAT('%', :keyword, '%'))
                   OR LOWER(d.note) LIKE LOWER(CONCAT('%', :keyword, '%'))
                   OR EXISTS (
                       SELECT 1 FROM ChiTietDonMon ctdm
                       JOIN ctdm.monAn monAn
                       WHERE ctdm.donMon = d
                         AND LOWER(monAn.name) LIKE LOWER(CONCAT('%', :keyword, '%'))
                   )
                   OR EXISTS (
                       SELECT 1 FROM ChiTietDatPhong ctdp
                       JOIN ctdp.phong p
                       WHERE ctdp.datPhong = dp
                         AND LOWER(p.roomNumber) LIKE LOWER(CONCAT('%', :keyword, '%'))
                   ))
            """)
    Page<DonMon> findKitchenOrdersPage(
            @Param("status") OrderStatus status,
            @Param("orderType") OrderType orderType,
            @Param("keyword") String keyword,
            Pageable pageable);

    @Query("""
            SELECT DISTINCT d FROM DonMon d
            LEFT JOIN FETCH d.banAn
            LEFT JOIN FETCH d.items item
            LEFT JOIN FETCH item.monAn
            WHERE d.id IN :ids
            """)
    List<DonMon> findKitchenOrdersWithDetails(@Param("ids") List<String> ids);
}
