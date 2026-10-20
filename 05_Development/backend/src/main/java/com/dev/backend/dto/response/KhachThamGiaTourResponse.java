package com.dev.backend.dto.response;

import com.dev.backend.constant.enums.ParticipantAttendance;
import lombok.Builder;
import lombok.Data;

import java.time.LocalDate;

/** UC16: người tham gia trong một booking tour. */
@Data
@Builder
public class KhachThamGiaTourResponse {
    private String id;
    private Integer sortOrder;
    private String fullName;
    private String phone;
    private LocalDate dateOfBirth;
    private Boolean isBooker;
    /** UC17: null = chưa điểm danh. */
    private ParticipantAttendance attendanceStatus;
}
