package com.dev.backend.repository;

import com.dev.backend.constant.enums.OpenClosedStatus;
import com.dev.backend.entity.SoKhach;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface SoKhachRepository extends JpaRepository<SoKhach, String> {
    Optional<SoKhach> findByDatPhong_Id(String datPhongId);
    Optional<SoKhach> findByDatPhong_IdAndStatus(String datPhongId, OpenClosedStatus status);
}

