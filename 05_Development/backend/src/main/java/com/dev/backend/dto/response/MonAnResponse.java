package com.dev.backend.dto.response;

import lombok.*;
import lombok.experimental.FieldDefaults;

import java.math.BigDecimal;

@FieldDefaults(level = AccessLevel.PRIVATE)
@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class MonAnResponse {
    String id;
    String nhomMonAnId;
    String nhomMonAnName;
    String code;
    String name;
    String description;
    BigDecimal price;
    String imageUrl;
    Integer prepMinutes;
    Boolean isAvailable;
}
