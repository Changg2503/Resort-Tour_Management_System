package com.dev.backend.repository;

import com.dev.backend.constant.enums.BookingStatus;
import com.dev.backend.entity.DatTour;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface DatTourRepository extends JpaRepository<DatTour, String>, JpaSpecificationExecutor<DatTour> {
    Optional<DatTour> findByIdAndStatus(String id, BookingStatus status);
}
