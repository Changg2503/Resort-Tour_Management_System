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

import static org.assertj.core.api.Assertions.assertThat;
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
}
