package com.dev.backend.dto.response;

import lombok.*;
import lombok.experimental.FieldDefaults;

@FieldDefaults(level = AccessLevel.PRIVATE)
@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class BanAnResponse {
    String id;
    String tableNumber;
    Integer capacity;
    String zone;
    Boolean isActive;
}
