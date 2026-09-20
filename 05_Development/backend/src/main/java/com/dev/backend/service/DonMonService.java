package com.dev.backend.service;

import com.dev.backend.constant.enums.OrderStatus;
import com.dev.backend.dto.request.DonMonRequest;
import com.dev.backend.dto.response.BaseResponse;
import com.dev.backend.dto.response.DonMonResponse;

import java.util.List;

public interface DonMonService {
    BaseResponse<DonMonResponse> placeOrder(DonMonRequest request, String nguoiDungId, boolean staffOrder);

    BaseResponse<List<DonMonResponse>> getKitchenOrders(OrderStatus status);

    BaseResponse<DonMonResponse> updateStatus(String id, OrderStatus targetStatus, String nguoiDungId);

    BaseResponse<DonMonResponse> chargeToRoom(String id, String nguoiDungId);
}
