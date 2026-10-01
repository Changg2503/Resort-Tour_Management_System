package com.dev.backend.repository;

import com.dev.backend.entity.NhatKyThongBao;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface NhatKyThongBaoRepository extends JpaRepository<NhatKyThongBao, String> {
}
