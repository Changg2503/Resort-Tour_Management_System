package com.dev.backend.mapper;

import com.dev.backend.dto.response.KhaiBaoLuuTruResponse;
import com.dev.backend.entity.KhaiBaoLuuTru;
import org.mapstruct.Builder;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(componentModel = "spring", builder = @Builder(disableBuilder = true))
public interface KhaiBaoLuuTruMapper {

    @Mapping(source = "chiTietDatPhong.id", target = "chiTietDatPhongId")
    @Mapping(source = "chiTietDatPhong.phong.roomNumber", target = "roomNumber")
    @Mapping(source = "exportedBy.fullName", target = "exportedByName")
    @Mapping(target = "idNumberMasked", ignore = true)   // cần giải mã — service set (BR-LEGAL-06)
    @Mapping(target = "hanKhaiBao", ignore = true)       // phụ thuộc thời điểm hiện tại — service set
    @Mapping(target = "trangThai", ignore = true)
    KhaiBaoLuuTruResponse toResponse(KhaiBaoLuuTru entity);
}
