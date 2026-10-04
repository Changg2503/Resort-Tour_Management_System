package com.dev.backend.service;

import com.dev.backend.dto.request.FolioPostChargeRequest;
import com.dev.backend.dto.response.FolioResponse;
import com.dev.backend.entity.DatPhong;

import java.util.List;

public interface FolioService {
    FolioResponse autoCreateFolioForCheckedInBooking(DatPhong datPhong);
    List<FolioResponse> layTatCaFolioAdmin();
    FolioResponse layChiTietFolio(String id);
    FolioResponse layChiTietFolioTheoBookingId(String bookingId);
    FolioResponse ghiNoFolio(String folioId, FolioPostChargeRequest request, String username);
    FolioResponse thanhToanQuyetToanFolio(String folioId, String username);
}
