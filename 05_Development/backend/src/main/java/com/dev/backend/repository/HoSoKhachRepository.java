package com.dev.backend.repository;

import com.dev.backend.constant.enums.BookingStatus;
import com.dev.backend.entity.HoSoKhach;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface HoSoKhachRepository extends JpaRepository<HoSoKhach, String> {
    Optional<HoSoKhach> findByNguoiDung_Id(String nguoiDungId);

    /** W2-m2: khóa dòng hồ sơ trước khi job xóa ảnh (tránh xóa ảnh vừa tải lên giữa lúc truy vấn và lúc xóa). */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select h from HoSoKhach h where h.nguoiDung.id = :uid")
    Optional<HoSoKhach> findForUpdateByNguoiDungId(@Param("uid") String nguoiDungId);

    /**
     * BR-LEGAL-08: id người dùng có ảnh giấy tờ cần xóa — booking CHECKED_OUT gần nhất có check-out ≤ cutoff,
     * không còn booking đang hoạt động (PENDING/CONFIRMED/CHECKED_IN) và ảnh được tải lên trước cutoff.
     */
    @Query("""
            select h.nguoiDung.id from HoSoKhach h
            where h.idDocumentImageUrl is not null
              and (h.idDocumentUploadedAt is null or h.idDocumentUploadedAt < :uploadedBefore)
              and exists (select 1 from DatPhong d
                          where d.nguoiDung.id = h.nguoiDung.id and d.status = :checkedOut)
              and not exists (select 1 from DatPhong d
                              where d.nguoiDung.id = h.nguoiDung.id
                                and (d.status in :activeStatuses
                                     or (d.status = :checkedOut and d.checkOutDate > :cutoff)))
            """)
    List<String> findUserIdsWithExpiredIdDocument(@Param("cutoff") LocalDate cutoff,
                                                  @Param("uploadedBefore") LocalDateTime uploadedBefore,
                                                  @Param("checkedOut") BookingStatus checkedOut,
                                                  @Param("activeStatuses") Collection<BookingStatus> activeStatuses);
}
