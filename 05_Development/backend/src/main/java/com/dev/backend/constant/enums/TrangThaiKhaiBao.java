package com.dev.backend.constant.enums;

/** Trạng thái thông báo lưu trú của một khách (Luật Cư trú Điều 30). */
public enum TrangThaiKhaiBao {
    /** Đã gửi thông báo cho công an cấp xã (exported_at != null). */
    DA_KHAI_BAO,
    /** Chưa gửi, còn trong hạn. */
    CHUA_KHAI_BAO,
    /** Chưa gửi và đã quá hạn (23h ngày đến, hoặc 8h sáng hôm sau nếu đến sau 23h). */
    QUA_HAN
}
