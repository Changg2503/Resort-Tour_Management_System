package com.dev.backend.repository;

import com.dev.backend.entity.LichKhoiHanhTour;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import com.dev.backend.dto.response.ManifestProjection;

import java.time.LocalDate;
import java.util.List;

@Repository
public interface LichKhoiHanhTourRepository extends JpaRepository<LichKhoiHanhTour, String>, JpaSpecificationExecutor<LichKhoiHanhTour> {

    @Query(value = "CALL sp_giu_cho_tour(:p_lich_khoi_hanh_id, :p_participants)", nativeQuery = true)
    void callSpGiuChoTour(@Param("p_lich_khoi_hanh_id") String lichKhoiHanhId, @Param("p_participants") Integer participants);

    @Query(value = "SELECT booking_code AS bookingCode, contact_name AS contactName, contact_phone AS contactPhone, num_participants AS numParticipants, status, departure_date AS departureDate FROM v_manifest_tour WHERE guide_id = :guideId AND departure_date = :date", nativeQuery = true)
    List<ManifestProjection> getManifestForGuide(@Param("guideId") String guideId, @Param("date") LocalDate date);
}
