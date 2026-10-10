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
import java.time.LocalTime;
import java.util.Collection;
import java.util.List;

@Repository
public interface DatBanRepository extends JpaRepository<DatBan, String> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select db from DatBan db left join fetch db.banAn where db.id = :id")
    java.util.Optional<DatBan> findByIdForUpdate(@Param("id") String id);

    @Query("""
            select distinct db.banAn.id
            from DatBan db
            where db.reservationDate = :reservationDate
              and db.banAn is not null
              and db.status in :statuses
              and db.slotStart < :slotEnd
              and db.slotEnd > :slotStart
            """)
    List<String> findOccupiedTableIds(
            @Param("reservationDate") LocalDate reservationDate,
            @Param("slotStart") LocalTime slotStart,
            @Param("slotEnd") LocalTime slotEnd,
            @Param("statuses") Collection<TableReservationStatus> statuses);

    List<DatBan> findByReservationDateOrderBySlotStartAsc(LocalDate reservationDate);

    List<DatBan> findByReservationDateAndStatusOrderBySlotStartAsc(
            LocalDate reservationDate,
            TableReservationStatus status);

    @EntityGraph(attributePaths = "banAn")
    @Query(value = """
            SELECT db FROM DatBan db
            LEFT JOIN db.banAn ba
            WHERE db.reservationDate = :reservationDate
              AND (:status IS NULL OR db.status = :status)
              AND (:keyword IS NULL
                   OR LOWER(db.contactName) LIKE LOWER(CONCAT('%', :keyword, '%'))
                   OR LOWER(db.contactPhone) LIKE LOWER(CONCAT('%', :keyword, '%'))
                   OR LOWER(ba.tableNumber) LIKE LOWER(CONCAT('%', :keyword, '%'))
                   OR LOWER(ba.zone) LIKE LOWER(CONCAT('%', :keyword, '%'))
                   OR LOWER(db.preferredZone) LIKE LOWER(CONCAT('%', :keyword, '%'))
                   OR LOWER(db.note) LIKE LOWER(CONCAT('%', :keyword, '%')))
            ORDER BY db.slotStart ASC, db.slotEnd ASC, db.createdAt ASC, db.id ASC
            """,
            countQuery = """
            SELECT COUNT(db) FROM DatBan db
            LEFT JOIN db.banAn ba
            WHERE db.reservationDate = :reservationDate
              AND (:status IS NULL OR db.status = :status)
              AND (:keyword IS NULL
                   OR LOWER(db.contactName) LIKE LOWER(CONCAT('%', :keyword, '%'))
                   OR LOWER(db.contactPhone) LIKE LOWER(CONCAT('%', :keyword, '%'))
                   OR LOWER(ba.tableNumber) LIKE LOWER(CONCAT('%', :keyword, '%'))
                   OR LOWER(ba.zone) LIKE LOWER(CONCAT('%', :keyword, '%'))
                   OR LOWER(db.preferredZone) LIKE LOWER(CONCAT('%', :keyword, '%'))
                   OR LOWER(db.note) LIKE LOWER(CONCAT('%', :keyword, '%')))
            """)
    Page<DatBan> findStaffReservationsPage(
            @Param("reservationDate") LocalDate reservationDate,
            @Param("status") TableReservationStatus status,
            @Param("keyword") String keyword,
            Pageable pageable);

    @EntityGraph(attributePaths = "banAn")
    @Query(value = """
            SELECT db FROM DatBan db
            WHERE db.status = com.dev.backend.constant.enums.TableReservationStatus.PENDING
            ORDER BY db.createdAt ASC, db.id ASC
            """,
            countQuery = """
            SELECT COUNT(db) FROM DatBan db
            WHERE db.status = com.dev.backend.constant.enums.TableReservationStatus.PENDING
            """)
    Page<DatBan> findPendingReservationsPage(Pageable pageable);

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
