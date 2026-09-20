package com.dev.backend.repository;

import com.dev.backend.entity.MonAn;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface MonAnRepository extends JpaRepository<MonAn, String> {
    List<MonAn> findByIsAvailableTrueAndNhomMonAn_IsActiveTrueOrderByNhomMonAn_SortOrderAscNameAsc();

    List<MonAn> findByIsAvailableTrueAndNhomMonAn_IdAndNhomMonAn_IsActiveTrueOrderByNameAsc(String nhomMonAnId);

    Optional<MonAn> findByIdAndIsAvailableTrueAndNhomMonAn_IsActiveTrue(String id);
}
