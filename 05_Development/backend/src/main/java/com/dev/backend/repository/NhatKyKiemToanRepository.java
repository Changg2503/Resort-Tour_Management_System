package com.dev.backend.repository;

import com.dev.backend.entity.NhatKyKiemToan;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface NhatKyKiemToanRepository extends JpaRepository<NhatKyKiemToan, String> {
    Page<NhatKyKiemToan> findByTargetTypeAndTargetIdOrderByCreatedAtDesc(String targetType, String targetId, Pageable pageable);
    Page<NhatKyKiemToan> findByActorIdOrderByCreatedAtDesc(String actorId, Pageable pageable);
}
