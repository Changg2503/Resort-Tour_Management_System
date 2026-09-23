package com.dev.backend.dto.response;

import lombok.*;
import lombok.experimental.FieldDefaults;

@FieldDefaults(level = AccessLevel.PRIVATE)
@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class NhomMonAnResponse {
    String id;
    String name;
    Integer sortOrder;
    Boolean isActive;
}
