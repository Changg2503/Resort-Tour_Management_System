package com.dev.backend.controller;

import com.dev.backend.dto.request.DatTourRequest;
import com.dev.backend.dto.response.BaseResponse;
import com.dev.backend.dto.response.ManifestProjection;
import com.dev.backend.entity.DatTour;
import com.dev.backend.service.entities.DatTourService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

@Tag(name = "Dat Tour", description = "API đặt tour và quản lý manifest")
@RestController
@RequestMapping("/api/tour-bookings")
@RequiredArgsConstructor
public class DatTourController {

    private final DatTourService datTourService;

    @Operation(summary = "Đặt tour")
    @PostMapping
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<BaseResponse<DatTour>> bookTour(
            @Valid @RequestBody DatTourRequest request) {
        BaseResponse<DatTour> response = datTourService.bookTour(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @Operation(summary = "Xem manifest (Dành cho Tour Guide)")
    @GetMapping("/manifest")
    @PreAuthorize("hasRole('TOUR_GUIDE') or hasRole('ADMIN')")
    public ResponseEntity<BaseResponse<List<ManifestProjection>>> getManifest(
            @RequestParam("date") @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return ResponseEntity.ok(datTourService.getTourManifest(date));
    }
}
