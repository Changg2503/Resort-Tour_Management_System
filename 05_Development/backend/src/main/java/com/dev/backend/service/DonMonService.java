package com.dev.backend.service;

import com.dev.backend.constant.enums.OrderStatus;
import com.dev.backend.constant.enums.OrderType;
import com.dev.backend.dto.request.DonMonRequest;
import com.dev.backend.dto.response.BaseResponse;
import com.dev.backend.dto.response.DonMonResponse;
import com.dev.backend.dto.response.MyDiningOrderResponse;
import com.dev.backend.dto.response.RoomServiceStayResponse;
import org.springframework.data.domain.Page;

import java.util.List;
import java.time.LocalDate;

public interface DonMonService {
    BaseResponse<DonMonResponse> placeOrder(DonMonRequest request, String nguoiDungId, boolean staffOrder);

    BaseResponse<Page<DonMonResponse>> getKitchenOrders(
            OrderStatus status, OrderType orderType, String keyword, LocalDate orderedDate, int page, int size);

    BaseResponse<Page<DonMonResponse>> getBillingOrders(OrderType orderType, Boolean folioCharged, String keyword, int page, int size);

    BaseResponse<List<RoomServiceStayResponse>> getRoomServiceStays();

    BaseResponse<Page<MyDiningOrderResponse>> getMyDiningOrders(String nguoiDungId, int page, int size);

    BaseResponse<DonMonResponse> updateStatus(
            String id,
            OrderStatus targetStatus,
            String cancellationReason,
            String nguoiDungId);

    BaseResponse<DonMonResponse> chargeToRoom(String id, String nguoiDungId);
}
