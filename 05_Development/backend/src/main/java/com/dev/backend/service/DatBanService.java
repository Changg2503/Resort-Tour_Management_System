package com.dev.backend.service;

import com.dev.backend.constant.enums.TableReservationStatus;
import com.dev.backend.dto.request.DatBanRequest;
import com.dev.backend.dto.response.BaseResponse;
import com.dev.backend.dto.response.DatBanResponse;

import java.time.LocalDate;
import java.util.List;

public interface DatBanService {
    BaseResponse<DatBanResponse> createReservation(DatBanRequest request, String nguoiDungId);

    BaseResponse<DatBanResponse> cancelReservation(String id, String nguoiDungId);

    BaseResponse<List<DatBanResponse>> getStaffReservations(LocalDate reservationDate, TableReservationStatus status);

    BaseResponse<DatBanResponse> updateReservationStatus(String id, TableReservationStatus targetStatus);

    BaseResponse<DatBanResponse> changeTable(String id, String banAnId);

    BaseResponse<DatBanResponse> createWalkInReservation(DatBanRequest request, String nguoiDungId);
}
