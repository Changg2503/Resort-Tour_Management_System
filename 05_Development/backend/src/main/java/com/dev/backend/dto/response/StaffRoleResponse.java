package com.dev.backend.dto.response;

import lombok.*;
import lombok.experimental.FieldDefaults;

/** GET /api/admin/roles — vai trò nhân viên có thể gán. */
@FieldDefaults(level = AccessLevel.PRIVATE)
@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class StaffRoleResponse {
    String code;
    String name;
}
