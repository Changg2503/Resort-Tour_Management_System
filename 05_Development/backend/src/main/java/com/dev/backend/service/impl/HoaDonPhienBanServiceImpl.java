package com.dev.backend.service.impl;

import com.dev.backend.constant.enums.OrderStatus;
import com.dev.backend.constant.enums.OrderType;
import com.dev.backend.constant.enums.TableReservationStatus;
import com.dev.backend.dto.response.BaseResponse;
import com.dev.backend.dto.response.DonMonItemResponse;
import com.dev.backend.dto.response.HoaDonPhienBanKotResponse;
import com.dev.backend.dto.response.HoaDonPhienBanResponse;
import com.dev.backend.entity.ChiTietDonMon;
import com.dev.backend.entity.DatBan;
import com.dev.backend.entity.DonMon;
import com.dev.backend.repository.DatBanRepository;
import com.dev.backend.repository.DonMonRepository;
import com.dev.backend.service.HoaDonPhienBanService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

@Service
@RequiredArgsConstructor
public class HoaDonPhienBanServiceImpl implements HoaDonPhienBanService {

    private final DatBanRepository datBanRepository;
    private final DonMonRepository donMonRepository;

    @Override
    @Transactional(readOnly = true)
    public BaseResponse<HoaDonPhienBanResponse> getInvoice(String datBanId) {
        if (datBanId == null || datBanId.isBlank()) {
            return BaseResponse.error(400, "Mã phiên đặt bàn không được để trống");
        }

        DatBan datBan = datBanRepository.findById(datBanId).orElse(null);
        if (datBan == null) {
            return BaseResponse.error(404, "Không tìm thấy phiên đặt bàn");
        }
        if (datBan.getStatus() == TableReservationStatus.CANCELLED
                || datBan.getStatus() == TableReservationStatus.NO_SHOW) {
            return BaseResponse.error(422, "Phiên đặt bàn không còn hiệu lực");
        }

        List<HoaDonPhienBanKotResponse> kots = mapKots(
                donMonRepository.findInvoiceOrdersByDatBanId(datBanId));
        BigDecimal total = kots.stream()
                .map(HoaDonPhienBanKotResponse::getTotalAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        HoaDonPhienBanResponse response = HoaDonPhienBanResponse.builder()
                .datBanId(datBan.getId())
                .sessionStatus(datBan.getStatus())
                .reservationDate(datBan.getReservationDate())
                .slotStart(datBan.getSlotStart())
                .slotEnd(datBan.getSlotEnd())
                .tableNumber(datBan.getBanAn() == null ? null : datBan.getBanAn().getTableNumber())
                .zone(datBan.getBanAn() == null ? null : datBan.getBanAn().getZone())
                .id(null)
                .invoiceNumber(null)
                .status(null)
                .createdAt(null)
                .updatedAt(null)
                .kots(kots)
                .totalAmount(total)
                .build();
        return BaseResponse.success(response);
    }

    private List<HoaDonPhienBanKotResponse> mapKots(List<DonMon> orders) {
        List<HoaDonPhienBanKotResponse> kots = new ArrayList<>();
        for (DonMon order : orders) {
            if (order.getOrderType() != OrderType.DINE_IN || order.getStatus() == OrderStatus.CANCELLED) {
                continue;
            }
            List<DonMonItemResponse> items = new ArrayList<>();
            BigDecimal kotTotal = BigDecimal.ZERO;
            for (ChiTietDonMon item : order.getItems()) {
                BigDecimal unitPrice = item.getUnitPrice();
                BigDecimal lineTotal = unitPrice.multiply(BigDecimal.valueOf(item.getQuantity()));
                kotTotal = kotTotal.add(lineTotal);
                items.add(DonMonItemResponse.builder()
                        .id(item.getId())
                        .monAnId(item.getMonAn().getId())
                        .monAnName(item.getMonAn().getName())
                        .quantity(item.getQuantity())
                        .unitPrice(unitPrice)
                        .lineTotal(lineTotal)
                        .note(item.getNote())
                        .build());
            }
            kots.add(HoaDonPhienBanKotResponse.builder()
                    .id(order.getId())
                    .orderCode(order.getOrderCode())
                    .status(order.getStatus())
                    .orderedAt(order.getOrderedAt())
                    .totalAmount(kotTotal)
                    .note(order.getNote())
                    .items(items)
                    .build());
        }
        return kots;
    }
}
