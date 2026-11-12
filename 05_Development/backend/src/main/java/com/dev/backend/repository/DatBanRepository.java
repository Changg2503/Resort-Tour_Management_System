package com.dev.backend.repository;

import com.dev.backend.constant.enums.TableReservationStatus;
import com.dev.backend.entity.DatBan;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Repository
public interface DatBanRepository extends JpaRepository<DatBan, String> {

    /** UC05: khách còn đặt bàn chưa diễn ra (từ hôm nay trở đi) thì chưa được xóa tài khoản. */
    boolean existsByNguoiDung_IdAndStatusInAndReservationDateGreaterThanEqual(
            String nguoiDungId, java.util.Collection<com.dev.backend.constant.enums.TableReservationStatus> statuses,
            java.time.LocalDate fromDate);
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select db from DatBan db left join fetch db.banAn where db.id = :id")
    java.util.Optional<DatBan> findByIdForUpdate(@Param("id") String id);

    boolean existsByBanAn_IdAndStatusAndIdNot(
            String banAnId,
            TableReservationStatus status,
            String id);

    @Query("""
            select distinct db.banAn.id
            from DatBan db
            where db.banAn is not null
              and db.status = :status
            """)
    List<String> findTableIdsByStatus(@Param("status") TableReservationStatus status);

    @Query(value = """
            SELECT DISTINCT db.ban_an_id
            FROM dat_ban db
            WHERE db.ban_an_id IS NOT NULL
              AND db.status IN (:statuses)
              AND db.reservation_date BETWEEN :candidateStartDate AND :candidateEndDate
              AND TIMESTAMP(db.reservation_date, db.slot_start) < :requestedEnd
              AND TIMESTAMP(
                    CASE
                      WHEN db.slot_end <= db.slot_start
                        THEN DATE_ADD(db.reservation_date, INTERVAL 1 DAY)
                      ELSE db.reservation_date
                    END,
                    db.slot_end
                  ) > :requestedStart
            """, nativeQuery = true)
    List<String> findOccupiedTableIdsInWindow(
            @Param("candidateStartDate") LocalDate candidateStartDate,
            @Param("candidateEndDate") LocalDate candidateEndDate,
            @Param("requestedStart") LocalDateTime requestedStart,
            @Param("requestedEnd") LocalDateTime requestedEnd,
            @Param("statuses") Collection<String> statuses);

    default List<String> findOccupiedTableIds(
            LocalDate reservationDate,
            LocalTime slotStart,
            LocalTime slotEnd,
            Collection<TableReservationStatus> statuses) {
        LocalDateTime requestedStart = LocalDateTime.of(reservationDate, slotStart);
        LocalDateTime requestedEnd = LocalDateTime.of(reservationDate, slotEnd);
        if (!slotEnd.isAfter(slotStart)) {
            requestedEnd = requestedEnd.plusDays(1);
        }

        Set<String> occupiedIds = new HashSet<>(findOccupiedTableIdsInWindow(
                reservationDate.minusDays(1),
                requestedEnd.toLocalDate(),
                requestedStart,
                requestedEnd,
                statuses.stream().map(TableReservationStatus::name).toList()));
        // @trace UC12 | BR-BIZ-26 - Lượt đang phục vụ chỉ được giải phóng khi đã kết thúc hợp lệ.
        occupiedIds.addAll(findTableIdsByStatus(TableReservationStatus.SEATED));
        return List.copyOf(occupiedIds);
    }

    List<DatBan> findByReservationDateOrderBySlotStartAsc(LocalDate reservationDate);

    List<DatBan> findByReservationDateAndStatusOrderBySlotStartAsc(
            LocalDate reservationDate,
            TableReservationStatus status);

    @EntityGraph(attributePaths = "banAn")
    Page<DatBan> findByNguoiDung_IdOrderByReservationDateDescSlotStartDescCreatedAtDesc(
            String nguoiDungId,
            Pageable pageable);

    @EntityGraph(attributePaths = "banAn")
    @Query(value = """
            SELECT db FROM DatBan db
            LEFT JOIN db.banAn ba
            WHERE (:startDate IS NULL OR db.reservationDate >= :startDate)
              AND (:endDate IS NULL OR db.reservationDate <= :endDate)
              AND (:status IS NULL OR db.status = :status)
              AND (:keyword IS NULL
                   OR LOWER(db.contactName) LIKE LOWER(CONCAT('%', :keyword, '%'))
                   OR LOWER(db.contactPhone) LIKE LOWER(CONCAT('%', :keyword, '%'))
                   OR LOWER(db.contactEmail) LIKE LOWER(CONCAT('%', :keyword, '%'))
                   OR LOWER(ba.tableNumber) LIKE LOWER(CONCAT('%', :keyword, '%'))
                   OR LOWER(ba.zone) LIKE LOWER(CONCAT('%', :keyword, '%'))
                   OR LOWER(db.preferredZone) LIKE LOWER(CONCAT('%', :keyword, '%'))
                   OR LOWER(db.note) LIKE LOWER(CONCAT('%', :keyword, '%')))
            ORDER BY CASE
                       WHEN db.status = com.dev.backend.constant.enums.TableReservationStatus.CONFIRMED THEN 0
                       WHEN db.status = com.dev.backend.constant.enums.TableReservationStatus.SEATED THEN 1
                       WHEN db.status IN (
                         com.dev.backend.constant.enums.TableReservationStatus.COMPLETED,
                         com.dev.backend.constant.enums.TableReservationStatus.NO_SHOW,
                         com.dev.backend.constant.enums.TableReservationStatus.CANCELLED
                       ) THEN 2
                       ELSE 3
                     END ASC,
                     CASE WHEN db.status IN (
                       com.dev.backend.constant.enums.TableReservationStatus.CONFIRMED,
                       com.dev.backend.constant.enums.TableReservationStatus.SEATED
                     ) THEN db.reservationDate END ASC,
                     CASE WHEN db.status IN (
                       com.dev.backend.constant.enums.TableReservationStatus.CONFIRMED,
                       com.dev.backend.constant.enums.TableReservationStatus.SEATED
                     ) THEN db.slotStart END ASC,
                     CASE WHEN db.status IN (
                       com.dev.backend.constant.enums.TableReservationStatus.CONFIRMED,
                       com.dev.backend.constant.enums.TableReservationStatus.SEATED
                     ) THEN db.createdAt END ASC,
                     CASE WHEN db.status IN (
                       com.dev.backend.constant.enums.TableReservationStatus.CONFIRMED,
                       com.dev.backend.constant.enums.TableReservationStatus.SEATED
                     ) THEN db.id END ASC,
                     CASE WHEN db.status IN (
                       com.dev.backend.constant.enums.TableReservationStatus.COMPLETED,
                       com.dev.backend.constant.enums.TableReservationStatus.NO_SHOW,
                       com.dev.backend.constant.enums.TableReservationStatus.CANCELLED
                     ) THEN db.reservationDate END DESC,
                     CASE WHEN db.status IN (
                       com.dev.backend.constant.enums.TableReservationStatus.COMPLETED,
                       com.dev.backend.constant.enums.TableReservationStatus.NO_SHOW,
                       com.dev.backend.constant.enums.TableReservationStatus.CANCELLED
                     ) THEN db.slotStart END DESC,
                     CASE WHEN db.status IN (
                       com.dev.backend.constant.enums.TableReservationStatus.COMPLETED,
                       com.dev.backend.constant.enums.TableReservationStatus.NO_SHOW,
                       com.dev.backend.constant.enums.TableReservationStatus.CANCELLED
                     ) THEN db.createdAt END DESC,
                     db.id DESC
            """,
            countQuery = """
            SELECT COUNT(db) FROM DatBan db
            LEFT JOIN db.banAn ba
            WHERE (:startDate IS NULL OR db.reservationDate >= :startDate)
              AND (:endDate IS NULL OR db.reservationDate <= :endDate)
              AND (:status IS NULL OR db.status = :status)
              AND (:keyword IS NULL
                   OR LOWER(db.contactName) LIKE LOWER(CONCAT('%', :keyword, '%'))
                   OR LOWER(db.contactPhone) LIKE LOWER(CONCAT('%', :keyword, '%'))
                   OR LOWER(db.contactEmail) LIKE LOWER(CONCAT('%', :keyword, '%'))
                   OR LOWER(ba.tableNumber) LIKE LOWER(CONCAT('%', :keyword, '%'))
                   OR LOWER(ba.zone) LIKE LOWER(CONCAT('%', :keyword, '%'))
                   OR LOWER(db.preferredZone) LIKE LOWER(CONCAT('%', :keyword, '%'))
                   OR LOWER(db.note) LIKE LOWER(CONCAT('%', :keyword, '%')))
            """)
    Page<DatBan> findStaffReservationsPage(
            @Param("startDate") LocalDate startDate,
            @Param("endDate") LocalDate endDate,
            @Param("status") TableReservationStatus status,
            @Param("keyword") String keyword,
            Pageable pageable);

    boolean existsByBanAn_Id(String banAnId);

    @Query("""
            select count(db) > 0
            from DatBan db
            where db.banAn.id = :banAnId
              and db.reservationDate = :reservationDate
              and db.status = :status
              and db.slotStart <= :time
              and db.slotEnd > :time
            """)
    boolean existsServingReservationAt(
            @Param("banAnId") String banAnId,
            @Param("reservationDate") LocalDate reservationDate,
            @Param("time") LocalTime time,
            @Param("status") TableReservationStatus status);
}
