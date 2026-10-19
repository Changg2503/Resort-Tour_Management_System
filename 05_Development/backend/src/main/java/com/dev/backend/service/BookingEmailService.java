package com.dev.backend.service;

import com.dev.backend.entity.DatBan;
import com.dev.backend.entity.DatPhong;
import com.dev.backend.entity.DatTour;

/**
 * Gửi email "đặt thành công" cho khách khi đơn chuyển sang CONFIRMED (đặt phòng, đặt bàn, đặt tour).
 * Gọi bên trong transaction nghiệp vụ: nội dung được dựng ngay (entity còn trong session),
 * email chỉ gửi SAU KHI commit và lỗi gửi không làm hỏng nghiệp vụ.
 */
public interface BookingEmailService {

    void guiEmailDatPhongThanhCong(DatPhong datPhong);

    void guiEmailDatBanThanhCong(DatBan datBan);

    void guiEmailDatTourThanhCong(DatTour datTour);
}
