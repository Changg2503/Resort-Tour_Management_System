package com.dev.backend.mapper;

import com.dev.backend.dto.response.BanAnResponse;
import com.dev.backend.entity.BanAn;
import org.springframework.stereotype.Component;

@Component
public class BanAnMapper {
    public BanAnResponse toResponse(BanAn entity) {
        if (entity == null) {
            return null;
        }
        return BanAnResponse.builder()
                .id(entity.getId())
                .tableNumber(entity.getTableNumber())
                .capacity(entity.getCapacity())
                .zone(entity.getZone())
                .isActive(entity.getIsActive())
                .build();
    }
}
