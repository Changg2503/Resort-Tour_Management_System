package com.dev.backend.repository;

import com.dev.backend.entity.NhomMonAn;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface NhomMonAnRepository extends JpaRepository<NhomMonAn, String> {
    List<NhomMonAn> findByIsActiveTrueOrderBySortOrderAscNameAsc();
}
