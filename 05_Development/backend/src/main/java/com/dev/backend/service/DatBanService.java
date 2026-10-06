package com.dev.backend.service;

import com.dev.backend.constant.enums.TableReservationStatus;
import com.dev.backend.dto.request.DatBanRequest;
import com.dev.backend.dto.response.BaseResponse;
import com.dev.backend.dto.response.DatBanResponse;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.time.LocalDate;

public interface DatBanService {
    BaseResponse<DatBanResponse> createReservation(DatBanRequest request, String nguoiDungId);

    BaseResponse<DatBanResponse> cancelReservation(String id, String nguoiDungId);

    BaseResponse<Page<DatBanResponse>> getStaffReservations(
            LocalDate reservationDate,
            TableReservationStatus status,
            String keyword,
            Pageable pageable);

    BaseResponse<DatBanResponse> updateReservationStatus(String id, TableReservationStatus targetStatus);

    BaseResponse<DatBanResponse> changeTable(String id, String banAnId);
}
