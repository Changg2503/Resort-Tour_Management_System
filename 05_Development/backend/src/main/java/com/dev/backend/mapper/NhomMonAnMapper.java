package com.dev.backend.mapper;

import com.dev.backend.dto.response.NhomMonAnResponse;
import com.dev.backend.entity.NhomMonAn;
import org.springframework.stereotype.Component;

@Component
public class NhomMonAnMapper {
    public NhomMonAnResponse toResponse(NhomMonAn entity) {
        if (entity == null) {
            return null;
        }
        return NhomMonAnResponse.builder()
                .id(entity.getId())
                .name(entity.getName())
                .sortOrder(entity.getSortOrder())
                .isActive(entity.getIsActive())
                .build();
    }
}
