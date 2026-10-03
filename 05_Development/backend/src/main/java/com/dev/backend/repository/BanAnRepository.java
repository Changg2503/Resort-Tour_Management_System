package com.dev.backend.repository;

import com.dev.backend.entity.BanAn;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;

@Repository
public interface BanAnRepository extends JpaRepository<BanAn, String> {
    List<BanAn> findAllByOrderByTableNumberAsc();

    List<BanAn> findByIsActiveTrueOrderByTableNumberAsc();

    List<BanAn> findByIsActiveTrueAndCapacityGreaterThanEqualOrderByCapacityAscTableNumberAsc(Integer capacity);

    List<BanAn> findByIsActiveTrueAndCapacityGreaterThanEqualAndIdNotInOrderByCapacityAscTableNumberAsc(
            Integer capacity,
            Collection<String> occupiedIds);

    boolean existsByTableNumber(String tableNumber);

    boolean existsByTableNumberAndIdNot(String tableNumber, String id);
}
