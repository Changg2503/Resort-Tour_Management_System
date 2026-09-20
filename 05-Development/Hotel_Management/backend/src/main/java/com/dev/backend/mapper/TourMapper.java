package com.dev.backend.mapper;

import com.dev.backend.dto.request.TourRequest;
import com.dev.backend.dto.response.TourResponse;
import com.dev.backend.entity.AnhTour;
import com.dev.backend.entity.LichKhoiHanhTour;
import com.dev.backend.entity.Tour;
import org.mapstruct.Builder;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

import java.util.List;

@Mapper(componentModel = "spring", builder = @Builder(disableBuilder = true))
public interface TourMapper {

    // ─── Request → Entity ───
    @Mapping(target = "id", ignore = true)
    @Mapping(target = "isActive", ignore = true)
    @Mapping(target = "createdAt", ignore = true)
    @Mapping(target = "updatedAt", ignore = true)
    @Mapping(target = "images", ignore = true)
    @Mapping(target = "departures", ignore = true)
    Tour toEntity(TourRequest request);

    // ─── Entity → Response ───
    @Mapping(source = "images", target = "images")
    @Mapping(source = "departures", target = "departures")
    TourResponse toResponse(Tour tour);

    // ─── Nested: AnhTour → ImageItem ───
    TourResponse.ImageItem toImageItem(AnhTour anhTour);

    List<TourResponse.ImageItem> toImageItems(List<AnhTour> images);

    // ─── Nested: LichKhoiHanhTour → DepartureItem ───
    @Mapping(source = "guide.id", target = "guideId")
    @Mapping(source = "guide.fullName", target = "guideName")
    TourResponse.DepartureItem toDepartureItem(LichKhoiHanhTour departure);

    List<TourResponse.DepartureItem> toDepartureItems(List<LichKhoiHanhTour> departures);
}
