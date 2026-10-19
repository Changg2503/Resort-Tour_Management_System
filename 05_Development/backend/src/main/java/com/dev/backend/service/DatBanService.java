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

    BaseResponse<DatBanResponse> createReservation(
            DatBanRequest request,
            String nguoiDungId,
            boolean staffRequest);

    BaseResponse<DatBanResponse> cancelReservation(String id, String nguoiDungId);

    BaseResponse<Page<DatBanResponse>> getStaffReservations(
            LocalDate reservationDate,
            TableReservationStatus status,
            String keyword,
            Pageable pageable);

    BaseResponse<Page<DatBanResponse>> getPendingReservations(int page, int size);

    BaseResponse<DatBanResponse> updateReservationStatus(
            String id,
            TableReservationStatus targetStatus,
            String cancellationReason);

    BaseResponse<DatBanResponse> confirmReservation(String id, String banAnId);

    BaseResponse<DatBanResponse> changeTable(String id, String banAnId);
}
