package com.dev.backend.dto.request;

import com.dev.backend.constant.enums.UserStatus;
import jakarta.validation.constraints.NotNull;
import lombok.*;
import lombok.experimental.FieldDefaults;

/** PATCH /api/admin/staff/{id}/status — chỉ nhận ACTIVE hoặc DISABLED (kiểm tra ở service). */
@AllArgsConstructor
@NoArgsConstructor
@Getter
@Setter
@Builder
@ToString
@FieldDefaults(level = AccessLevel.PRIVATE)
public class StaffStatusChangeRequest {

    @NotNull(message = "Vui lòng chọn trạng thái")
    UserStatus status;
}
