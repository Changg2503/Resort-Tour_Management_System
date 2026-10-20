package com.dev.backend.service.impl;

import com.dev.backend.dto.request.MonAnRequest;
import com.dev.backend.dto.response.BaseResponse;
import com.dev.backend.dto.response.MonAnResponse;
import com.dev.backend.entity.MonAn;
import com.dev.backend.entity.NhomMonAn;
import com.dev.backend.mapper.MonAnMapper;
import com.dev.backend.mapper.NhomMonAnMapper;
import com.dev.backend.repository.ChiTietDonMonRepository;
import com.dev.backend.repository.MonAnRepository;
import com.dev.backend.repository.NhomMonAnRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class MonAnServiceImplTest {

    @Mock private NhomMonAnRepository nhomMonAnRepository;
    @Mock private MonAnRepository monAnRepository;
    @Mock private ChiTietDonMonRepository chiTietDonMonRepository;
    @Mock private NhomMonAnMapper nhomMonAnMapper;
    @Mock private MonAnMapper monAnMapper;

    @InjectMocks
    private MonAnServiceImpl service;

    @Test
    void createItem_rejectsNonPositivePrice() {
        BaseResponse<MonAnResponse> result = service.createItem(request(BigDecimal.ZERO));

        assertThat(result.getCode()).isEqualTo(400);
        verify(monAnRepository, never()).save(any());
    }

    @Test
    void createItem_rejectsDecimalPrice() {
        BaseResponse<MonAnResponse> result = service.createItem(request(new BigDecimal("10.5")));

        assertThat(result.getCode()).isEqualTo(400);
        verify(monAnRepository, never()).save(any());
    }

    @Test
    void createItem_acceptsIntegralPriceWithTrailingZeros() {
        NhomMonAn category = NhomMonAn.builder().name("Món chính").build();
        when(nhomMonAnRepository.findById("category-id")).thenReturn(Optional.of(category));
        when(monAnRepository.existsByCode("M001")).thenReturn(false);
        when(monAnRepository.save(any(MonAn.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(monAnMapper.toResponse(any(MonAn.class))).thenReturn(MonAnResponse.builder().build());

        BaseResponse<MonAnResponse> result = service.createItem(request(new BigDecimal("1000.00")));

        assertThat(result.getCode()).isEqualTo(201);
        ArgumentCaptor<MonAn> captor = ArgumentCaptor.forClass(MonAn.class);
        verify(monAnRepository).save(captor.capture());
        assertThat(captor.getValue().getPrice()).isEqualByComparingTo("1000");
    }

    @Test
    void createItem_rejectsPriceAboveDatabasePrecision() {
        BaseResponse<MonAnResponse> result = service.createItem(request(new BigDecimal("10000000000000")));

        assertThat(result.getCode()).isEqualTo(400);
        verify(monAnRepository, never()).save(any());
    }

    private MonAnRequest request(BigDecimal price) {
        return MonAnRequest.builder()
                .nhomMonAnId("category-id")
                .code("M001")
                .name("Món thử")
                .price(price)
                .prepMinutes(5)
                .build();
    }
}
