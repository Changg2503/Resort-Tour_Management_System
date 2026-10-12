package com.dev.backend.repository;

import com.dev.backend.entity.MonAn;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface MonAnRepository extends JpaRepository<MonAn, String> {
    Page<MonAn> findAllBy(Pageable pageable);

    @Query(
            value = """
                    SELECT m
                    FROM MonAn m
                    JOIN m.nhomMonAn n
                    WHERE (:groupId IS NULL OR n.id = :groupId)
                      AND (
                        :keyword IS NULL
                        OR LOWER(m.code) LIKE LOWER(CONCAT('%', :keyword, '%'))
                        OR LOWER(m.name) LIKE LOWER(CONCAT('%', :keyword, '%'))
                        OR LOWER(n.name) LIKE LOWER(CONCAT('%', :keyword, '%'))
                      )
                    ORDER BY n.sortOrder ASC, m.name ASC
                    """,
            countQuery = """
                    SELECT COUNT(m)
                    FROM MonAn m
                    JOIN m.nhomMonAn n
                    WHERE (:groupId IS NULL OR n.id = :groupId)
                      AND (
                        :keyword IS NULL
                        OR LOWER(m.code) LIKE LOWER(CONCAT('%', :keyword, '%'))
                        OR LOWER(m.name) LIKE LOWER(CONCAT('%', :keyword, '%'))
                        OR LOWER(n.name) LIKE LOWER(CONCAT('%', :keyword, '%'))
                      )
                    """
    )
    Page<MonAn> searchAdminItems(
            @Param("keyword") String keyword,
            @Param("groupId") String groupId,
            Pageable pageable);

    List<MonAn> findByIsAvailableTrueAndNhomMonAn_IsActiveTrueOrderByNhomMonAn_SortOrderAscNameAsc();

    Page<MonAn> findByIsAvailableTrueAndNhomMonAn_IsActiveTrue(Pageable pageable);

    List<MonAn> findByIsAvailableTrueAndNhomMonAn_IdAndNhomMonAn_IsActiveTrueOrderByNameAsc(String nhomMonAnId);

    Page<MonAn> findByIsAvailableTrueAndNhomMonAn_IdAndNhomMonAn_IsActiveTrue(
            String nhomMonAnId,
            Pageable pageable);

    Optional<MonAn> findByIdAndIsAvailableTrueAndNhomMonAn_IsActiveTrue(String id);

    boolean existsByCode(String code);

    boolean existsByCodeAndIdNot(String code, String id);

    boolean existsByNhomMonAn_Id(String nhomMonAnId);
}
