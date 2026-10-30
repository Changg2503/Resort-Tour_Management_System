package com.dev.backend.util;

import com.dev.backend.constant.enums.IdType;

import java.util.regex.Pattern;

/**
 * Quy tắc định dạng số giấy tờ dùng chung (đặt phòng tại quầy, check-in, khai báo lưu trú).
 * Khớp với quy tắc hồ sơ khách (HoSoKhachServiceImpl): CCCD đúng 12 chữ số, hộ chiếu 6–9 ký tự chữ/số.
 * Số truyền vào phải đã chuẩn hóa bằng CryptoService.normalizeIdNumber (bỏ khoảng trắng/gạch, viết hoa).
 */
public final class GiayToUtils {

    public static final Pattern CCCD = Pattern.compile("^\\d{12}$");
    public static final Pattern HO_CHIEU = Pattern.compile("^[A-Z0-9]{6,9}$");
    /** Giấy tờ khác (giấy khai sinh của trẻ...) */
    public static final Pattern KHAC = Pattern.compile("^[A-Z0-9]{4,20}$");
    /** Không rõ loại giấy tờ (dữ liệu cũ / đơn online) — chỉ kiểm tra thô. */
    public static final Pattern KHONG_RO = Pattern.compile("^[0-9A-Z]{8,20}$");

    private GiayToUtils() {
    }

    /** null nếu hợp lệ, ngược lại là thông báo lỗi (chủ ngữ do nơi gọi ghép vào, vd "của khách A"). */
    public static String loiDinhDang(IdType idType, String normalized, String chuThe) {
        String cua = chuThe == null || chuThe.isBlank() ? "" : " " + chuThe;
        if (normalized == null || normalized.isBlank()) {
            return "Số giấy tờ" + cua + " không được để trống";
        }
        if (idType == null) {
            return KHONG_RO.matcher(normalized).matches() ? null
                    : "Số CCCD/Hộ chiếu" + cua + " phải từ 8 đến 20 ký tự chữ/số";
        }
        return switch (idType) {
            case CCCD -> CCCD.matcher(normalized).matches() ? null
                    : "Số CCCD" + cua + " phải gồm đúng 12 chữ số";
            case PASSPORT -> HO_CHIEU.matcher(normalized).matches() ? null
                    : "Số hộ chiếu" + cua + " phải gồm 6–9 ký tự chữ/số";
            case OTHER -> KHAC.matcher(normalized).matches() ? null
                    : "Số giấy tờ" + cua + " phải từ 4 đến 20 ký tự chữ/số";
        };
    }
}
