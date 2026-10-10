package com.dev.backend.dto.response;

import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;

@Data
@Builder
public class ChiTietDatPhongResponse {
    private String id;
    private String hangPhongId;
    private String hangPhongName;
    private String phongId;
    private String roomNumber;
    private BigDecimal ratePerNight;
}
