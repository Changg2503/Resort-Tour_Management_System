package com.dev.backend.mapper;

import com.dev.backend.dto.response.MonAnResponse;
import com.dev.backend.entity.MonAn;
import org.springframework.stereotype.Component;

@Component
public class MonAnMapper {
    public MonAnResponse toResponse(MonAn entity) {
        if (entity == null) {
            return null;
        }
        return MonAnResponse.builder()
                .id(entity.getId())
                .nhomMonAnId(entity.getNhomMonAn() != null ? entity.getNhomMonAn().getId() : null)
                .nhomMonAnName(entity.getNhomMonAn() != null ? entity.getNhomMonAn().getName() : null)
                .code(entity.getCode())
                .name(entity.getName())
                .description(entity.getDescription())
                .price(entity.getPrice())
                .imageUrl(entity.getImageUrl())
                .prepMinutes(entity.getPrepMinutes())
                .isAvailable(entity.getIsAvailable())
                .build();
    }
}
