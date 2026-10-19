package com.dev.backend.mapper;

import com.dev.backend.dto.response.TongQuanResponse;
import com.dev.backend.entity.ChiTietDatPhong;
import com.dev.backend.entity.DatPhong;
import com.dev.backend.entity.HangPhong;
import com.dev.backend.entity.LichKhoiHanhTour;
import com.dev.backend.entity.Phong;
import org.mapstruct.Builder;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

import java.util.List;
import java.util.Objects;

@Mapper(componentModel = "spring", builder = @Builder(disableBuilder = true))
public interface TongQuanMapper {

    @Mapping(source = "id", target = "datPhongId")
    @Mapping(target = "soKhach", expression = "java(soKhach(datPhong))")
    @Mapping(target = "soPhong", expression = "java(soPhong(datPhong))")
    @Mapping(target = "hangPhong", expression = "java(hangPhong(datPhong))")
    @Mapping(target = "quaHan", ignore = true)   // phụ thuộc ngày hiện tại — service set
    TongQuanResponse.LuotLuuTru toLuotLuuTru(DatPhong datPhong);

    @Mapping(source = "id", target = "lichKhoiHanhId")
    @Mapping(source = "tour.code", target = "tourCode")
    @Mapping(source = "tour.name", target = "tourName")
    @Mapping(source = "guide.fullName", target = "guideName")
    TongQuanResponse.ChuyenTour toChuyenTour(LichKhoiHanhTour lichKhoiHanh);

    default int soKhach(DatPhong datPhong) {
        int nguoiLon = datPhong.getNumAdults() == null ? 0 : datPhong.getNumAdults();
        int treEm = datPhong.getNumChildren() == null ? 0 : datPhong.getNumChildren();
        return nguoiLon + treEm;
    }

    /** Số phòng đã gán; trước khi check-in có thể chưa gán phòng nào. */
    default List<String> soPhong(DatPhong datPhong) {
        return datPhong.getDetails().stream()
                .map(ChiTietDatPhong::getPhong)
                .filter(Objects::nonNull)
                .map(Phong::getRoomNumber)
                .distinct()
                .sorted()
                .toList();
    }

    default List<String> hangPhong(DatPhong datPhong) {
        return datPhong.getDetails().stream()
                .map(ChiTietDatPhong::getHangPhong)
                .filter(Objects::nonNull)
                .map(HangPhong::getName)
                .distinct()
                .toList();
    }
}
