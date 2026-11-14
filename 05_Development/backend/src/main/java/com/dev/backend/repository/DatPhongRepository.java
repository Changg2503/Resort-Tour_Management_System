package com.dev.backend.repository;

import com.dev.backend.constant.enums.BookingStatus;
import com.dev.backend.entity.DatPhong;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface DatPhongRepository extends JpaRepository<DatPhong, String>,
        JpaSpecificationExecutor<DatPhong> {

    List<DatPhong> findByNguoiDung_IdOrderByCreatedAtDesc(String nguoiDungId);

    Optional<DatPhong> findByBookingCode(String bookingCode);

    Optional<DatPhong> findByIdAndStatusAndNguoiDung_Id(String id, BookingStatus status, String nguoiDungId);

    Optional<DatPhong> findByBookingCodeAndStatusAndNguoiDung_Id(
            String bookingCode,
            BookingStatus status,
            String nguoiDungId);

    Optional<DatPhong> findFirstByNguoiDung_IdAndStatusOrderByCheckInDateDesc(
            String nguoiDungId,
            BookingStatus status);

    /**
     * UC08, UC09: nạp kèm chi tiết + hạng phòng + phòng cho 1 trang danh sách admin (tránh N+1).
     * Tách khỏi query phân trang vì fetch collection trên query có limit khiến Hibernate cắt trang trong RAM.
     */
    @EntityGraph(attributePaths = {"details", "details.hangPhong", "details.phong"})
    List<DatPhong> findByIdIn(Collection<String> ids);

    /** PAY-12: giới hạn số đơn chờ thanh toán cùng email / SĐT (chống spam giữ phòng). */
    long countByContactEmailIgnoreCaseAndStatus(String contactEmail, BookingStatus status);

    long countByContactPhoneAndStatus(String contactPhone, BookingStatus status);

    /** PAY-11: nhân viên tìm lượt lưu trú theo mã đơn (kể cả khách không có tài khoản). */
    @Query(value = """
            select dp.id as id,
                   dp.booking_code as bookingCode,
                   dp.status as status,
                   dp.nguoi_dung_id as nguoiDungId
            from dat_phong dp
            where dp.booking_code = :bookingCode
              and dp.status = :status
            limit 1
            """, nativeQuery = true)
    Optional<Module3BookingInfo> findModule3BookingByCodeAndStatus(
            @Param("bookingCode") String bookingCode,
            @Param("status") String status);

    /** PAY-11: nhân viên tìm lượt lưu trú đang ở theo số phòng. */
    @Query(value = """
            select dp.id as id,
                   dp.booking_code as bookingCode,
                   dp.status as status,
                   dp.nguoi_dung_id as nguoiDungId
            from dat_phong dp
            join chi_tiet_dat_phong ctdp on ctdp.dat_phong_id = dp.id
            join phong p on p.id = ctdp.phong_id
            where p.room_number = :roomNumber
              and dp.status = :status
            order by dp.check_in_date desc
            limit 1
            """, nativeQuery = true)
    Optional<Module3BookingInfo> findModule3BookingByRoomNumberAndStatus(
            @Param("roomNumber") String roomNumber,
            @Param("status") String status);

    Optional<DatPhong> findByIdAndStatus(String id, BookingStatus status);

    /** UC05 / BR-BIZ-10: còn booking CONFIRMED/CHECKED_IN thì không được xóa dữ liệu. */
    boolean existsByNguoiDung_IdAndStatusIn(String nguoiDungId, Collection<BookingStatus> statuses);

    /** BR-LEGAL-08 (kiểm tra lại trước khi xóa ảnh): còn lần check-out sau mốc cutoff không. */
    boolean existsByNguoiDung_IdAndStatusAndCheckOutDateAfter(String nguoiDungId, BookingStatus status, LocalDate date);

    @Query(value = """
            select dp.id as id,
                   dp.booking_code as bookingCode,
                   dp.status as status,
                   dp.nguoi_dung_id as nguoiDungId
            from dat_phong dp
            where dp.id = :id
              and dp.status = :status
              and dp.nguoi_dung_id = :nguoiDungId
            limit 1
            """, nativeQuery = true)
    Optional<Module3BookingInfo> findModule3BookingByIdAndStatusAndUser(
            @Param("id") String id,
            @Param("status") String status,
            @Param("nguoiDungId") String nguoiDungId);

    @Query(value = """
            select dp.id as id,
                   dp.booking_code as bookingCode,
                   dp.status as status,
                   dp.nguoi_dung_id as nguoiDungId
            from dat_phong dp
            where dp.booking_code = :bookingCode
              and dp.status = :status
              and dp.nguoi_dung_id = :nguoiDungId
            limit 1
            """, nativeQuery = true)
    Optional<Module3BookingInfo> findModule3BookingByCodeAndStatusAndUser(
            @Param("bookingCode") String bookingCode,
            @Param("status") String status,
            @Param("nguoiDungId") String nguoiDungId);

    @Query(value = """
            select dp.id as id,
                   dp.booking_code as bookingCode,
                   dp.status as status,
                   dp.nguoi_dung_id as nguoiDungId
            from dat_phong dp
            where dp.nguoi_dung_id = :nguoiDungId
              and dp.status = :status
            order by dp.check_in_date desc
            limit 1
            """, nativeQuery = true)
    Optional<Module3BookingInfo> findModule3LatestBookingByUserAndStatus(
            @Param("nguoiDungId") String nguoiDungId,
            @Param("status") String status);

    @Query(value = """
            select dp.id as id,
                   dp.booking_code as bookingCode,
                   dp.status as status,
                   dp.nguoi_dung_id as nguoiDungId
            from dat_phong dp
            where dp.id = :id
            limit 1
            """, nativeQuery = true)
    Optional<Module3BookingInfo> findModule3BookingInfoById(@Param("id") String id);

    @Query(value = """
            select p.room_number
            from chi_tiet_dat_phong ctdp
            join phong p on p.id = ctdp.phong_id
            where ctdp.dat_phong_id = :datPhongId
            order by ctdp.id asc
            limit 1
            """, nativeQuery = true)
    Optional<String> findModule3RoomNumberByBookingId(@Param("datPhongId") String datPhongId);

    /**
     * UC11: phòng Room Service phải thuộc booking CHECKED_IN, đã được gán, chưa checkout.
     * Luồng check-in Module 2 hiện đánh dấu phòng vật lý OCCUPIED nhưng chưa luôn ghi actual_check_in;
     * vì vậy chấp nhận một trong hai dấu hiệu, đồng thời loại các liên kết phòng đang mơ hồ.
     */
    @Query(value = """
            select p.id as roomId,
                   p.room_number as roomNumber,
                   dp.id as datPhongId,
                   dp.booking_code as bookingCode,
                   dp.contact_name as contactName,
                   dp.contact_phone as contactPhone,
                   dp.check_out_date as checkOutDate
            from chi_tiet_dat_phong ctdp
            join dat_phong dp on dp.id = ctdp.dat_phong_id
            join phong p on p.id = ctdp.phong_id
            where dp.status = :status
              and ctdp.phong_id is not null
              and ctdp.actual_check_out is null
              and (ctdp.actual_check_in is not null or p.occupancy_status = 'OCCUPIED')
              and not exists (
                  select 1
                  from chi_tiet_dat_phong other_ctdp
                  join dat_phong other_dp on other_dp.id = other_ctdp.dat_phong_id
                  join phong other_p on other_p.id = other_ctdp.phong_id
                  where other_ctdp.phong_id = ctdp.phong_id
                    and other_ctdp.id <> ctdp.id
                    and other_dp.status = :status
                    and other_ctdp.actual_check_out is null
                    and (other_ctdp.actual_check_in is not null or other_p.occupancy_status = 'OCCUPIED')
              )
            order by p.room_number asc, dp.booking_code asc
            """, nativeQuery = true)
    List<RoomServiceStayInfo> findModule3RoomServiceStays(@Param("status") String status);

    /** UC11: cùng tiêu chí với danh sách Room Service để xác minh lại phòng trước khi tạo KOT. */
    @Query(value = """
            select p.id as roomId,
                   p.room_number as roomNumber,
                   dp.id as datPhongId,
                   dp.booking_code as bookingCode,
                   dp.contact_name as contactName,
                   dp.contact_phone as contactPhone,
                   dp.check_out_date as checkOutDate
            from chi_tiet_dat_phong ctdp
            join dat_phong dp on dp.id = ctdp.dat_phong_id
            join phong p on p.id = ctdp.phong_id
            where p.id = :roomId
              and dp.status = :status
              and ctdp.phong_id is not null
              and ctdp.actual_check_out is null
              and (ctdp.actual_check_in is not null or p.occupancy_status = 'OCCUPIED')
              and not exists (
                  select 1
                  from chi_tiet_dat_phong other_ctdp
                  join dat_phong other_dp on other_dp.id = other_ctdp.dat_phong_id
                  join phong other_p on other_p.id = other_ctdp.phong_id
                  where other_ctdp.phong_id = ctdp.phong_id
                    and other_ctdp.id <> ctdp.id
                    and other_dp.status = :status
                    and other_ctdp.actual_check_out is null
                    and (other_ctdp.actual_check_in is not null or other_p.occupancy_status = 'OCCUPIED')
              )
            limit 1
            """, nativeQuery = true)
    Optional<RoomServiceStayInfo> findModule3RoomServiceStayByRoomId(
            @Param("roomId") String roomId,
            @Param("status") String status);

    /** UC11: lấy thông tin xác minh của lượt lưu trú liên kết với KOT Room Service. */
    @Query(value = """
            select p.id as roomId,
                   p.room_number as roomNumber,
                   dp.id as datPhongId,
                   dp.booking_code as bookingCode,
                   dp.contact_name as contactName,
                   dp.contact_phone as contactPhone,
                   dp.check_out_date as checkOutDate
            from chi_tiet_dat_phong ctdp
            join dat_phong dp on dp.id = ctdp.dat_phong_id
            join phong p on p.id = ctdp.phong_id
            where dp.id = :datPhongId
              and dp.status = :status
              and ctdp.phong_id is not null
              and ctdp.actual_check_out is null
              and (ctdp.actual_check_in is not null or p.occupancy_status = 'OCCUPIED')
            order by p.room_number asc
            limit 1
            """, nativeQuery = true)
    Optional<RoomServiceStayInfo> findModule3RoomServiceStayByBookingId(
            @Param("datPhongId") String datPhongId,
            @Param("status") String status);

    interface Module3BookingInfo {
        String getId();

        String getBookingCode();

        String getStatus();

        String getNguoiDungId();
    }

    interface RoomServiceStayInfo {
        String getRoomId();
        String getRoomNumber();
        String getDatPhongId();
        String getBookingCode();
        String getContactName();
        String getContactPhone();
        LocalDate getCheckOutDate();
    }
}
