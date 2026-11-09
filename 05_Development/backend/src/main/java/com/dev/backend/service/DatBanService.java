package com.dev.backend.service;

import com.dev.backend.constant.enums.TableReservationStatus;
import com.dev.backend.dto.request.DatBanRequest;
import com.dev.backend.dto.response.BaseResponse;
import com.dev.backend.dto.response.DatBanResponse;
import com.dev.backend.dto.response.MyDiningReservationResponse;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.time.LocalDate;

public interface DatBanService {
    BaseResponse<DatBanResponse> createReservation(DatBanRequest request, String nguoiDungId);

    BaseResponse<DatBanResponse> createReservation(
            DatBanRequest request,
            String nguoiDungId,
            boolean staffRequest);

    BaseResponse<Page<DatBanResponse>> getStaffReservations(
            LocalDate startDate,
            LocalDate endDate,
            TableReservationStatus status,
            String keyword,
            Pageable pageable);

    BaseResponse<Page<MyDiningReservationResponse>> getMyReservations(String nguoiDungId, Pageable pageable);

    BaseResponse<DatBanResponse> updateReservationStatus(
            String id,
            TableReservationStatus targetStatus,
            String cancellationReason);

    BaseResponse<DatBanResponse> changeTable(String id, String banAnId);
}
