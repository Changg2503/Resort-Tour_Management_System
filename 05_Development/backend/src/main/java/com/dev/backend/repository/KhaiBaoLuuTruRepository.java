package com.dev.backend.repository;

import com.dev.backend.entity.KhaiBaoLuuTru;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface KhaiBaoLuuTruRepository extends JpaRepository<KhaiBaoLuuTru, String> {

    String FETCH = "select k from KhaiBaoLuuTru k "
            + "join fetch k.chiTietDatPhong ct join fetch ct.datPhong dp "
            + "left join fetch ct.phong left join fetch ct.hangPhong left join fetch k.exportedBy ";
    String ORDER = " order by dp.checkInDate, dp.bookingCode, k.isPrimaryGuest desc, k.declaredAt";

    List<KhaiBaoLuuTru> findByChiTietDatPhong_Id(String chiTietDatPhongId);

    /** Khách đến (được khai báo) trong khoảng [from, to). */
    @Query(FETCH + "where k.declaredAt >= :from and k.declaredAt < :to" + ORDER)
    List<KhaiBaoLuuTru> timTheoThoiDiemKhaiBao(@Param("from") LocalDateTime from, @Param("to") LocalDateTime to);

    /** Mọi bản khai báo chưa gửi công an (dùng tính tồn đọng / quá hạn). */
    @Query(FETCH + "where k.exportedAt is null" + ORDER)
    List<KhaiBaoLuuTru> timChuaKhaiBao();

    @Query(FETCH + "where dp.id = :datPhongId" + ORDER)
    List<KhaiBaoLuuTru> timTheoDatPhong(@Param("datPhongId") String datPhongId);

    @Query(FETCH + "where k.id in :ids" + ORDER)
    List<KhaiBaoLuuTru> timTheoIds(@Param("ids") Collection<String> ids);

    @Query(FETCH + "where k.id = :id")
    Optional<KhaiBaoLuuTru> timTheoId(@Param("id") String id);
}
