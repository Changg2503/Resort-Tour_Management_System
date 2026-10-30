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

    @Query("""
            SELECT d FROM DonMon d
            LEFT JOIN d.nguoiDung orderUser
            LEFT JOIN d.datBan db
            LEFT JOIN d.datPhong dp
            WHERE orderUser.id = :nguoiDungId
               OR db.nguoiDung.id = :nguoiDungId
               OR dp.nguoiDung.id = :nguoiDungId
            ORDER BY d.orderedAt DESC, d.orderCode DESC
            """)
    Page<DonMon> findMyDiningOrdersPage(@Param("nguoiDungId") String nguoiDungId, Pageable pageable);

    @Query("""
            SELECT DISTINCT d FROM DonMon d
            LEFT JOIN FETCH d.banAn
            LEFT JOIN FETCH d.items item
            LEFT JOIN FETCH item.monAn
            WHERE d.id IN :ids
            """)
    List<DonMon> findMyDiningOrdersWithDetails(@Param("ids") List<String> ids);

    @Query(value = """
            SELECT d FROM DonMon d
            LEFT JOIN d.banAn ba
            LEFT JOIN d.datPhong dp
            WHERE (:status IS NULL OR d.status = :status)
              AND (:orderType IS NULL OR d.orderType = :orderType)
              AND (:orderedStart IS NULL OR (d.orderedAt >= :orderedStart AND d.orderedAt < :orderedEnd))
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
            ORDER BY CASE
                       WHEN d.status = com.dev.backend.constant.enums.OrderStatus.PREPARING THEN 1
                       WHEN d.status = com.dev.backend.constant.enums.OrderStatus.PENDING THEN 2
                       WHEN d.status = com.dev.backend.constant.enums.OrderStatus.SERVED THEN 3
                       WHEN d.status = com.dev.backend.constant.enums.OrderStatus.CANCELLED THEN 4
                       ELSE 5
                     END,
                     CASE
                       WHEN d.status = com.dev.backend.constant.enums.OrderStatus.PREPARING
                         OR d.status = com.dev.backend.constant.enums.OrderStatus.PENDING THEN d.orderedAt
                       ELSE NULL
                     END ASC,
                     CASE
                       WHEN d.status = com.dev.backend.constant.enums.OrderStatus.PREPARING
                         OR d.status = com.dev.backend.constant.enums.OrderStatus.PENDING THEN d.orderCode
                       ELSE NULL
                     END ASC,
                     CASE
                       WHEN d.status = com.dev.backend.constant.enums.OrderStatus.SERVED
                         OR d.status = com.dev.backend.constant.enums.OrderStatus.CANCELLED THEN d.orderedAt
                       ELSE NULL
                     END DESC,
                     CASE
                       WHEN d.status = com.dev.backend.constant.enums.OrderStatus.SERVED
                         OR d.status = com.dev.backend.constant.enums.OrderStatus.CANCELLED THEN d.orderCode
                       ELSE NULL
                     END DESC,
                     d.id ASC
            """,
            countQuery = """
            SELECT COUNT(d) FROM DonMon d
            LEFT JOIN d.banAn ba
            LEFT JOIN d.datPhong dp
            WHERE (:status IS NULL OR d.status = :status)
              AND (:orderType IS NULL OR d.orderType = :orderType)
              AND (:orderedStart IS NULL OR (d.orderedAt >= :orderedStart AND d.orderedAt < :orderedEnd))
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
            @Param("orderedStart") java.time.LocalDateTime orderedStart,
            @Param("orderedEnd") java.time.LocalDateTime orderedEnd,
            Pageable pageable);

    @Query(value = """
            SELECT d FROM DonMon d
            LEFT JOIN d.banAn ba
            LEFT JOIN d.datPhong dp
            WHERE d.status = com.dev.backend.constant.enums.OrderStatus.SERVED
              AND (:orderType IS NULL OR d.orderType = :orderType)
              AND (:folioCharged IS NULL
                   OR (:folioCharged = true AND EXISTS (
                       SELECT 1 FROM GiaoDichSoKhach gd
                       WHERE gd.sourceRefType = com.dev.backend.constant.enums.SourceRefType.FOOD_ORDER
                         AND gd.sourceRefId = d.id
                   ))
                   OR (:folioCharged = false AND NOT EXISTS (
                       SELECT 1 FROM GiaoDichSoKhach gd
                       WHERE gd.sourceRefType = com.dev.backend.constant.enums.SourceRefType.FOOD_ORDER
                         AND gd.sourceRefId = d.id
                   )))
              AND (:keyword IS NULL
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
            ORDER BY CASE
                       WHEN EXISTS (
                         SELECT 1 FROM GiaoDichSoKhach gd
                         WHERE gd.sourceRefType = com.dev.backend.constant.enums.SourceRefType.FOOD_ORDER
                           AND gd.sourceRefId = d.id
                       ) THEN 2
                       ELSE 1
                     END,
                     d.servedAt DESC,
                     d.orderedAt DESC,
                     d.orderCode DESC,
                     d.id ASC
            """,
            countQuery = """
            SELECT COUNT(d) FROM DonMon d
            LEFT JOIN d.banAn ba
            LEFT JOIN d.datPhong dp
            WHERE d.status = com.dev.backend.constant.enums.OrderStatus.SERVED
              AND (:orderType IS NULL OR d.orderType = :orderType)
              AND (:folioCharged IS NULL
                   OR (:folioCharged = true AND EXISTS (
                       SELECT 1 FROM GiaoDichSoKhach gd
                       WHERE gd.sourceRefType = com.dev.backend.constant.enums.SourceRefType.FOOD_ORDER
                         AND gd.sourceRefId = d.id
                   ))
                   OR (:folioCharged = false AND NOT EXISTS (
                       SELECT 1 FROM GiaoDichSoKhach gd
                       WHERE gd.sourceRefType = com.dev.backend.constant.enums.SourceRefType.FOOD_ORDER
                         AND gd.sourceRefId = d.id
                   )))
              AND (:keyword IS NULL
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
    Page<DonMon> findBillingOrdersPage(
            @Param("orderType") OrderType orderType,
            @Param("folioCharged") Boolean folioCharged,
            @Param("keyword") String keyword,
            Pageable pageable);

    @Query("SELECT MAX(d.orderCode) FROM DonMon d WHERE d.orderCode LIKE CONCAT(:prefix, '%')")
    String findMaxOrderCodeByPrefix(@Param("prefix") String prefix);

    @Query(value = "SELECT GET_LOCK(:lockName, :timeoutSeconds)", nativeQuery = true)
    Integer acquireOrderCodeLock(@Param("lockName") String lockName, @Param("timeoutSeconds") int timeoutSeconds);

    @Query(value = "SELECT RELEASE_LOCK(:lockName)", nativeQuery = true)
    Integer releaseOrderCodeLock(@Param("lockName") String lockName);

    @Query("""
            SELECT DISTINCT d FROM DonMon d
            LEFT JOIN FETCH d.banAn
            LEFT JOIN FETCH d.items item
            LEFT JOIN FETCH item.monAn
            WHERE d.id IN :ids
            """)
    List<DonMon> findKitchenOrdersWithDetails(@Param("ids") List<String> ids);

    @Query("""
            SELECT DISTINCT d FROM DonMon d
            LEFT JOIN FETCH d.items item
            LEFT JOIN FETCH item.monAn
            WHERE d.datBan.id = :datBanId
              AND d.orderType = com.dev.backend.constant.enums.OrderType.DINE_IN
              AND d.status <> com.dev.backend.constant.enums.OrderStatus.CANCELLED
            ORDER BY d.orderedAt ASC, d.orderCode ASC
            """)
    List<DonMon> findInvoiceOrdersByDatBanId(@Param("datBanId") String datBanId);
}
