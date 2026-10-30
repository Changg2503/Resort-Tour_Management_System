package com.dev.backend.dto.request;

import com.dev.backend.constant.enums.Gender;
import com.dev.backend.constant.enums.IdType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Size;
import lombok.Data;
import lombok.ToString;

import java.time.LocalDate;

/** Thêm khách lưu trú đến sau / sửa bản khai báo (trang Khai báo lưu trú). */
@Data
public class KhaiBaoLuuTruRequest {

    /** Chỉ dùng khi thêm mới hoặc chuyển khách sang phòng khác trong cùng đơn. */
    private String chiTietDatPhongId;

    @NotBlank(message = "Họ tên khách không được để trống")
    @Size(max = 150, message = "Họ tên tối đa 150 ký tự")
    private String fullName;

    @NotNull(message = "Ngày sinh không được để trống")
    @PastOrPresent(message = "Ngày sinh không hợp lệ")
    private LocalDate dateOfBirth;

    @NotNull(message = "Giới tính không được để trống")
    private Gender gender;

    @NotNull(message = "Loại giấy tờ không được để trống")
    private IdType idType;

    /** Khi sửa: để trống = giữ số giấy tờ cũ. Khi thêm mới: bắt buộc. */
    @ToString.Exclude   // BR-LEGAL-01: không lộ số giấy tờ khi log request
    private String idNumber;

    @NotBlank(message = "Quốc tịch không được để trống")
    @Size(max = 80, message = "Quốc tịch tối đa 80 ký tự")
    private String nationality;

    @Size(max = 255, message = "Địa chỉ thường trú tối đa 255 ký tự")
    private String permanentAddress;

    @Size(max = 150, message = "Lý do lưu trú tối đa 150 ký tự")
    private String stayPurpose;
}
