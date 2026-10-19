package com.dev.backend.repository;

import com.dev.backend.constant.enums.SourceRefType;
import com.dev.backend.entity.GiaoDichSoKhach;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;

@Repository
public interface GiaoDichSoKhachRepository extends JpaRepository<GiaoDichSoKhach, String> {
    boolean existsBySourceRefTypeAndSourceRefId(SourceRefType sourceRefType, String sourceRefId);

    /** Các sourceRefId đã có giao dịch folio — kiểm tra nhiều KOT trong 1 query. */
    @Query("""
            select gd.sourceRefId from GiaoDichSoKhach gd
            where gd.sourceRefType = :sourceRefType and gd.sourceRefId in :sourceRefIds
            """)
    List<String> findSourceRefIds(
            @Param("sourceRefType") SourceRefType sourceRefType,
            @Param("sourceRefIds") Collection<String> sourceRefIds);

    @Modifying
    @Query(value = """
            insert into giao_dich_so_khach
                (id, so_khach_id, transaction_type, direction, amount, description,
                 source_ref_type, source_ref_id, business_date, posted_by)
            values
                (UUID(), :soKhachId, :transactionType, :direction, :amount, :description,
                 :sourceRefType, :sourceRefId, :businessDate, :postedBy)
            """, nativeQuery = true)
    int insertFolioTransaction(
            @Param("soKhachId") String soKhachId,
            @Param("transactionType") String transactionType,
            @Param("direction") String direction,
            @Param("amount") BigDecimal amount,
            @Param("description") String description,
            @Param("sourceRefType") String sourceRefType,
            @Param("sourceRefId") String sourceRefId,
            @Param("businessDate") LocalDate businessDate,
            @Param("postedBy") String postedBy);
}
