package com.dev.backend.repository;

import com.dev.backend.entity.ChiTietDonMon;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface ChiTietDonMonRepository extends JpaRepository<ChiTietDonMon, String> {
    boolean existsByMonAn_Id(String monAnId);
}
