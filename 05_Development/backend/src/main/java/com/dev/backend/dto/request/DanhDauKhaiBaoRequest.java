package com.dev.backend.dto.request;

import jakarta.validation.constraints.NotEmpty;
import lombok.Data;

import java.util.List;

/** Danh sách bản khai báo lễ tân xác nhận đã gửi công an cấp xã. */
@Data
public class DanhDauKhaiBaoRequest {
    @NotEmpty(message = "Chưa chọn khách nào")
    private List<String> ids;
}
