package com.dev.backend.dto.request;

import jakarta.validation.constraints.NotBlank;
import lombok.*;
import lombok.experimental.FieldDefaults;

/** PATCH /api/admin/staff/{id}/role — BR-BIZ-05: thay toàn bộ vai trò bằng đúng 1 vai trò. */
@AllArgsConstructor
@NoArgsConstructor
@Getter
@Setter
@Builder
@ToString
@FieldDefaults(level = AccessLevel.PRIVATE)
public class StaffRoleChangeRequest {

    @NotBlank(message = "Vui lòng chọn vai trò")
    String roleCode;
}
