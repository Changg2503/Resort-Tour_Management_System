package com.dev.backend.dto.request;

import jakarta.validation.constraints.NotNull;
import lombok.*;
import lombok.experimental.FieldDefaults;

@FieldDefaults(level = AccessLevel.PRIVATE)
@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class ModerateReviewRequest {

    @NotNull(message = "Trạng thái hiển thị không được để trống")
    Boolean isVisible;
}
