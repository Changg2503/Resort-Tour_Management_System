package com.dev.backend.dto.request;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import com.dev.backend.validation.StrongPassword;
import lombok.*;
import lombok.experimental.FieldDefaults;

/**
 * Dữ liệu client gửi lên khi đăng ký.
 * Các annotation jakarta.validation sẽ được kiểm tra tự động nhờ @Valid ở controller;
 * sai thì GlobalExceptionHandler trả 400 kèm tên trường bị lỗi.
 */
@FieldDefaults(level = AccessLevel.PRIVATE)
@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class RegisterRequest {

    @NotBlank(message = "Email không được để trống")
    @Email(message = "Email không đúng định dạng")
    // W2-m5: domain dành riêng cho tài khoản đã ẩn danh (UC05)
    @jakarta.validation.constraints.Pattern(regexp = "^(?i)(?!.*@anonymized\\.local$).*$", message = "Email không hợp lệ")
    @Size(max = 190, message = "Email tối đa 190 ký tự")
    String email;

    /** BR-BIZ-01 / BR01-1: 8–64 ký tự, có chữ hoa, chữ thường và chữ số. */
    @NotBlank(message = "Mật khẩu không được để trống")
    @StrongPassword
    String password;

    @NotBlank(message = "Họ tên không được để trống")
    @Size(max = 150, message = "Họ tên tối đa 150 ký tự")
    String fullName;

    @Pattern(regexp = "^(0|\\+84)\\d{9,10}$", message = "Số điện thoại không hợp lệ")
    String phone;   // không bắt buộc, nhưng nếu có thì phải đúng dạng

    // @AssertTrue coi null là hợp lệ nên cần thêm @NotNull để bắt buộc client gửi lên
    @NotNull(message = "Bạn cần đồng ý với Điều khoản chung")
    @AssertTrue(message = "Bạn cần đồng ý với Điều khoản chung")
    Boolean acceptTerms;

    @NotNull(message = "Bạn cần đồng ý với Chính sách bảo mật thông tin")
    @AssertTrue(message = "Bạn cần đồng ý với Chính sách bảo mật thông tin")
    Boolean acceptPrivacyPolicy;
}
