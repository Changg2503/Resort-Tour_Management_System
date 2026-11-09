package com.dev.backend.service.impl;

import com.dev.backend.dto.response.BaseResponse;
import com.dev.backend.entity.BanAn;
import com.dev.backend.mapper.BanAnMapper;
import com.dev.backend.repository.BanAnRepository;
import com.dev.backend.repository.DatBanRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.time.LocalDate;
import java.time.LocalTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class BanAnServiceImplTest {

    @Mock private BanAnRepository banAnRepository;
    @Mock private DatBanRepository datBanRepository;
    @Mock private BanAnMapper banAnMapper;

    @InjectMocks
    private BanAnServiceImpl service;

    @Test
    void getActiveZones_returnsOnlyUniqueNonBlankZonesInStableOrder() {
        when(banAnRepository.findByIsActiveTrueOrderByTableNumberAsc()).thenReturn(List.of(
                BanAn.builder().zone("  Hồ Bơi  ").build(),
                BanAn.builder().zone("Sảnh Chính").build(),
                BanAn.builder().zone("hồ bơi").build(),
                BanAn.builder().zone(" ").build(),
                BanAn.builder().zone(null).build()));

        BaseResponse<List<String>> result = service.getActiveZones();

        assertThat(result.getData()).containsExactly("Hồ Bơi", "Sảnh Chính");
    }

    @Test
    void getAvailableTables_excludesTableWithAnActiveSeatedReservation() {
        BanAn seatedTable = BanAn.builder().tableNumber("T01").capacity(2).isActive(true).build();
        seatedTable.setId("seated-table");
        BanAn availableTable = BanAn.builder().tableNumber("T02").capacity(4).isActive(true).build();
        availableTable.setId("available-table");
        when(datBanRepository.findOccupiedTableIds(
                eq(LocalDate.of(2026, 10, 28)), eq(LocalTime.of(14, 0)), eq(LocalTime.of(16, 0)), anyList()))
                .thenReturn(List.of("seated-table"));
        when(banAnRepository.findByIsActiveTrueAndCapacityGreaterThanEqualAndIdNotInOrderByCapacityAscTableNumberAsc(
                2, List.of("seated-table"))).thenReturn(List.of(availableTable));
        when(banAnMapper.toResponse(availableTable)).thenReturn(
                com.dev.backend.dto.response.BanAnResponse.builder().id("available-table").build());

        BaseResponse<List<com.dev.backend.dto.response.BanAnResponse>> result = service.getAvailableTables(
                com.dev.backend.dto.request.BanAnAvailabilityRequest.builder()
                        .reservationDate(LocalDate.of(2026, 10, 28))
                        .slotStart(LocalTime.of(14, 0))
                        .slotEnd(LocalTime.of(16, 0))
                        .partySize(2)
                        .build());

        assertThat(result.getData()).extracting(com.dev.backend.dto.response.BanAnResponse::getId)
                .containsExactly("available-table");
    }
}
