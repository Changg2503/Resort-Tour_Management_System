package com.dev.backend.dto.request;

import jakarta.validation.constraints.*;
import jakarta.validation.Valid;
import lombok.Data;

import java.util.List;

/**
 * UC16 — Đặt Tour du lịch.
 *
 * Business Rules được validate ngay tại tầng request:
 * - BR-BIZ-31: concurrency xử lý tại service (UPDATE ... WHERE còn đủ chỗ)
 * - BR-LEGAL-19, BR-BIZ-32: capacity / thời điểm khởi hành kiểm tra tại service
 */
@Data
public class DatTourRequest {

    @NotBlank(message = "Vui lòng chọn lịch khởi hành")
    private String lichKhoiHanhId;

    @NotNull(message = "Số người tham gia là bắt buộc")
    @Min(value = 1, message = "Số người tham gia tối thiểu là 1")
    @Max(value = 100, message = "Số người tham gia tối đa là 100")
    private Integer numParticipants;

    /**
     * UC16: thông tin từng người tham gia — số phần tử phải bằng numParticipants
     * (kiểm tra tại service).
     */
    @NotEmpty(message = "Vui lòng nhập thông tin người tham gia")
    private List<@Valid KhachThamGiaTourRequest> participants;

    @NotBlank(message = "Tên liên hệ là bắt buộc")
    @Size(max = 150, message = "Tên liên hệ tối đa 150 ký tự")
    private String contactName;

    /** Bắt buộc với đơn khách tự đặt (kiểm tra tại service); lễ tân đặt tại quầy thì không bắt buộc. */
    @Email(message = "Email liên hệ không hợp lệ")
    @Size(max = 190, message = "Email liên hệ tối đa 190 ký tự")
    private String contactEmail;

    @NotBlank(message = "Số điện thoại liên hệ là bắt buộc")
    @Pattern(regexp = "^0[0-9]{9,10}$",
             message = "Số điện thoại phải là số VN hợp lệ (10-11 chữ số, bắt đầu bằng 0)")
    private String contactPhone;

    /**
     * Lễ tân đặt hộ tại quầy: id tài khoản của khách để gắn booking (khách thấy trong "Dịch vụ đã đặt của tôi").
     * Bỏ trống = khách vãng lai. Khách tự đặt thì bỏ qua trường này — booking luôn gắn tài khoản đang đăng nhập.
     */
    private String customerId;

    /**
     * True nếu khách muốn ghi nợ chi phí tour vào phòng đang ở (BR16-2).
     */
    private Boolean chargeToRoom = false;

    /**
     * ID đặt phòng đang CHECKED_IN. Khách tự đặt: không truyền thì lấy lượt lưu trú CHECKED_IN gần nhất
     * của tài khoản. Lễ tân đặt hộ (PAY-11): bắt buộc truyền.
     */
    private String datPhongId;

    @Size(max = 500, message = "Ghi chú đặc biệt tối đa 500 ký tự")
    private String specialRequests;
}
