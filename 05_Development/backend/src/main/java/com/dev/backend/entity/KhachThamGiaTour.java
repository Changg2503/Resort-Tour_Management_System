package com.dev.backend.entity;

import com.dev.backend.constant.enums.ParticipantAttendance;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDate;

/** UC16: một người tham gia trong booking tour đặt cho nhiều người. */
@Entity
@Table(name = "khach_tham_gia_tour")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class KhachThamGiaTour extends BaseEntity {
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "dat_tour_id", nullable = false)
    private DatTour datTour;

    /** Thứ tự hiển thị: 1 = Khách 1. */
    @Column(name = "sort_order", nullable = false)
    private Integer sortOrder;

    @Column(name = "full_name", nullable = false, length = 150)
    private String fullName;

    @Column(name = "phone", length = 20)
    private String phone;

    @Column(name = "date_of_birth")
    private LocalDate dateOfBirth;

    /** Người đặt tour cũng là một người tham gia. */
    @Column(name = "is_booker", nullable = false)
    @Builder.Default
    private Boolean isBooker = false;

    /** UC17: kết quả điểm danh của HDV, null = chưa điểm danh. */
    @Enumerated(EnumType.STRING)
    @Column(name = "attendance_status", length = 10)
    private ParticipantAttendance attendanceStatus;
}
