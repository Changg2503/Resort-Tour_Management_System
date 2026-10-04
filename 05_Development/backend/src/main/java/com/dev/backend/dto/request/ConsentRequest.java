package com.dev.backend.dto.request;

import com.dev.backend.constant.enums.ConsentType;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/** UC02 — POST /api/me/ho-so/consent. */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class ConsentRequest {
    @NotNull(message = "Loại đồng ý không được để trống")
    private ConsentType consentType;
}
