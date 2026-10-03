package com.dev.backend.repository;

import com.dev.backend.constant.enums.TableReservationStatus;
import com.dev.backend.entity.DatBan;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Collection;
import java.util.List;

@Repository
public interface DatBanRepository extends JpaRepository<DatBan, String> {
    @Query("""
            select distinct db.banAn.id
            from DatBan db
            where db.reservationDate = :reservationDate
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
