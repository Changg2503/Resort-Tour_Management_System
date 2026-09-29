package com.dev.backend.repository;

import com.dev.backend.entity.Tour;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

@Repository
public interface TourRepository extends JpaRepository<Tour, String> {

    List<Tour> findByIsActiveTrueOrderByCreatedAtDesc();

    Page<Tour> findByIsActiveTrueOrderByCreatedAtDesc(Pageable pageable);

    Optional<Tour> findByCodeAndIsActiveTrue(String code);

    @Query("""
            SELECT t FROM Tour t
            WHERE t.isActive = true
              AND (:keyword IS NULL OR LOWER(t.name) LIKE LOWER(CONCAT('%', :keyword, '%'))
                   OR LOWER(t.description) LIKE LOWER(CONCAT('%', :keyword, '%')))
              AND (:minPrice IS NULL OR t.pricePerPerson >= :minPrice)
              AND (:maxPrice IS NULL OR t.pricePerPerson <= :maxPrice)
            ORDER BY t.createdAt DESC
            """)
    Page<Tour> search(
            @Param("keyword") String keyword,
            @Param("minPrice") BigDecimal minPrice,
            @Param("maxPrice") BigDecimal maxPrice,
            Pageable pageable
    );

    boolean existsByCodeIgnoreCase(String code);

    boolean existsByCodeIgnoreCaseAndIdNot(String code, String id);

    /** UC04 — Admin xem cả tour đang ngừng bán; active = null là tất cả. */
    @Query("""
            SELECT t FROM Tour t
            WHERE (:keyword IS NULL
                   OR LOWER(t.name) LIKE LOWER(CONCAT('%', :keyword, '%'))
                   OR LOWER(t.code) LIKE LOWER(CONCAT('%', :keyword, '%')))
              AND (:active IS NULL OR t.isActive = :active)
            ORDER BY t.createdAt DESC
            """)
    Page<Tour> adminSearch(
            @Param("keyword") String keyword,
            @Param("active") Boolean active,
            Pageable pageable
    );
}
