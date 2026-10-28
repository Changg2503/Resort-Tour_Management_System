package com.dev.backend.controller;

import com.dev.backend.dto.request.FolioPostChargeRequest;
import com.dev.backend.dto.response.FolioResponse;
import com.dev.backend.service.FolioService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/folio")
@RequiredArgsConstructor
public class FolioController {

    private final FolioService folioService;

    @GetMapping("/admin/all")
    @PreAuthorize("hasAnyRole('RECEPTIONIST', 'MANAGER', 'ADMIN', 'FNB_STAFF')")
    public ResponseEntity<List<FolioResponse>> layTatCaFolioAdmin() {
        return ResponseEntity.ok(folioService.layTatCaFolioAdmin());
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('RECEPTIONIST', 'MANAGER', 'ADMIN', 'FNB_STAFF')")
    public ResponseEntity<FolioResponse> layChiTietFolio(@PathVariable String id) {
        return ResponseEntity.ok(folioService.layChiTietFolio(id));
    }

    @GetMapping("/booking/{bookingId}")
    @PreAuthorize("hasAnyRole('RECEPTIONIST', 'MANAGER', 'ADMIN', 'FNB_STAFF')")
    public ResponseEntity<FolioResponse> layChiTietFolioTheoBookingId(@PathVariable String bookingId) {
        return ResponseEntity.ok(folioService.layChiTietFolioTheoBookingId(bookingId));
    }

    @PostMapping("/admin/{id}/post-charge")
    @PreAuthorize("hasAnyRole('RECEPTIONIST', 'MANAGER', 'ADMIN', 'FNB_STAFF')")
    public ResponseEntity<FolioResponse> ghiNoFolio(
            @PathVariable String id,
            @Valid @RequestBody FolioPostChargeRequest request,
            Authentication authentication) {
        String username = authentication != null ? authentication.getName() : null;
        return ResponseEntity.ok(folioService.ghiNoFolio(id, request, username));
    }

    @PostMapping("/admin/{id}/settle")
    @PreAuthorize("hasAnyRole('RECEPTIONIST', 'MANAGER', 'ADMIN')")
    public ResponseEntity<FolioResponse> thanhToanQuyetToanFolio(
            @PathVariable String id,
            Authentication authentication) {
        String username = authentication != null ? authentication.getName() : null;
        return ResponseEntity.ok(folioService.thanhToanQuyetToanFolio(id, username));
    }
}
