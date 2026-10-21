package com.dev.backend.repository;

import com.dev.backend.entity.BanAn;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

import jakarta.persistence.LockModeType;

@Repository
public interface BanAnRepository extends JpaRepository<BanAn, String> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select ba from BanAn ba where ba.id = :id")
    Optional<BanAn> findByIdForUpdate(@Param("id") String id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            select ba from BanAn ba
            where ba.isActive = true
              and ba.capacity >= :partySize
              and (:preferredZone is null or lower(ba.zone) = lower(:preferredZone))
            order by ba.capacity asc, ba.tableNumber asc
            """)
    List<BanAn> findAllocationCandidatesForUpdate(
            @Param("partySize") Integer partySize,
            @Param("preferredZone") String preferredZone);

    List<BanAn> findAllByOrderByTableNumberAsc();

    List<BanAn> findByIsActiveTrueOrderByTableNumberAsc();

    List<BanAn> findByIsActiveTrueAndCapacityGreaterThanEqualOrderByCapacityAscTableNumberAsc(Integer capacity);

    List<BanAn> findByIsActiveTrueAndCapacityGreaterThanEqualAndIdNotInOrderByCapacityAscTableNumberAsc(
            Integer capacity,
            Collection<String> occupiedIds);

    boolean existsByTableNumber(String tableNumber);

    boolean existsByTableNumberAndIdNot(String tableNumber, String id);
}
