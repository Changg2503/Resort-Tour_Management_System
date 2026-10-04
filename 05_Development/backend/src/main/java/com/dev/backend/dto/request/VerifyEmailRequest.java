package com.dev.backend.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.*;
import lombok.experimental.FieldDefaults;

/** UC01 bước 7–8 / BR-BIZ-04: token trong link xác thực email. */
@FieldDefaults(level = AccessLevel.PRIVATE)
@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class VerifyEmailRequest {

    @NotBlank(message = "Thiếu mã xác thực")
    @Size(max = 200, message = "Mã xác thực không hợp lệ")
    String token;
}
