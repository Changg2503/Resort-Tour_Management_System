package com.dev.backend.dto.request;

import com.dev.backend.constant.enums.TableReservationStatus;
import jakarta.validation.constraints.NotNull;
import lombok.*;
import lombok.experimental.FieldDefaults;

@FieldDefaults(level = AccessLevel.PRIVATE)
@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class DatBanStatusRequest {
    @NotNull(message = "Trạng thái đích không được để trống")
    TableReservationStatus status;
    String cancellationReason;
}
