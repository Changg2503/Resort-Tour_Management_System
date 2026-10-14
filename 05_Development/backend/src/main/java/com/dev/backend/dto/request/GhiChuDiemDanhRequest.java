package com.dev.backend.dto.request;

import jakarta.validation.constraints.Size;
import lombok.Data;

/** UC17 — HDV ghi chú khi điểm danh một đơn đặt tour (để trống = xóa ghi chú). */
@Data
public class GhiChuDiemDanhRequest {

    @Size(max = 500, message = "Ghi chú điểm danh tối đa 500 ký tự")
    private String attendanceNote;
}
