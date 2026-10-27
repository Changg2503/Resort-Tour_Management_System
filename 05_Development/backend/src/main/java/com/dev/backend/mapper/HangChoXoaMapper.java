package com.dev.backend.mapper;

import com.dev.backend.dto.response.HangChoXoaResponse;
import com.dev.backend.entity.HangChoXoaDuLieu;
import org.mapstruct.Builder;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(componentModel = "spring", builder = @Builder(disableBuilder = true))
public interface HangChoXoaMapper {

    // ----- Entity -> Response -----
    @Mapping(target = "bookingCode", ignore = true)   // service tự gán (lấy theo lô từ dat_phong / dat_tour)
    @Mapping(target = "heldByName", source = "heldBy.fullName")
    @Mapping(target = "purgedByName", source = "purgedBy.fullName")
    @Mapping(target = "purgeRequestedByName", source = "purgeRequestedBy.fullName")
    HangChoXoaResponse toResponse(HangChoXoaDuLieu hangCho);
}
