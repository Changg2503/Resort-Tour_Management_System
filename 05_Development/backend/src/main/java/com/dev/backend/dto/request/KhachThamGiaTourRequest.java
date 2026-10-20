package com.dev.backend.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Past;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.time.LocalDate;

/** UC16: thông tin một người tham gia tour. */
@Data
public class KhachThamGiaTourRequest {

    @NotBlank(message = "Họ tên người tham gia là bắt buộc")
    @Size(max = 150, message = "Họ tên người tham gia tối đa 150 ký tự")
    private String fullName;

    @Pattern(regexp = "^$|^0[0-9]{9,10}$",
             message = "Số điện thoại người tham gia phải là số VN hợp lệ (10-11 chữ số, bắt đầu bằng 0)")
    private String phone;

    @Past(message = "Ngày sinh phải là ngày trong quá khứ")
    private LocalDate dateOfBirth;

    /** True nếu đây là người đặt tour (tối đa 1 người trong danh sách). */
    private Boolean isBooker = false;
}
