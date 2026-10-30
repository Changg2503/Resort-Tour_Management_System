package com.dev.backend.service.impl;

import com.dev.backend.constant.enums.TrangThaiKhaiBao;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Hạn thông báo lưu trú — Luật Cư trú Điều 30. */
class KhaiBaoLuuTruServiceImplTest {

    @Test
    void denTruoc23h_hanLa23hCungNgay() {
        assertEquals(LocalDateTime.of(2026, 10, 28, 23, 0),
                KhaiBaoLuuTruServiceImpl.tinhHanKhaiBao(LocalDateTime.of(2026, 10, 28, 14, 5)));
        assertEquals(LocalDateTime.of(2026, 10, 28, 23, 0),
                KhaiBaoLuuTruServiceImpl.tinhHanKhaiBao(LocalDateTime.of(2026, 10, 28, 0, 30)));
        assertEquals(LocalDateTime.of(2026, 10, 28, 23, 0),
                KhaiBaoLuuTruServiceImpl.tinhHanKhaiBao(LocalDateTime.of(2026, 10, 28, 22, 59)));
    }

    @Test
    void denTu23h_hanLa8hSangHomSau() {
        assertEquals(LocalDateTime.of(2026, 10, 29, 8, 0),
                KhaiBaoLuuTruServiceImpl.tinhHanKhaiBao(LocalDateTime.of(2026, 10, 28, 23, 0)));
        assertEquals(LocalDateTime.of(2026, 11, 1, 8, 0),
                KhaiBaoLuuTruServiceImpl.tinhHanKhaiBao(LocalDateTime.of(2026, 10, 31, 23, 45)));
        assertNull(KhaiBaoLuuTruServiceImpl.tinhHanKhaiBao(null));
    }

    @Test
    void trangThai() {
        LocalDateTime han = LocalDateTime.of(2026, 10, 28, 23, 0);
        assertEquals(TrangThaiKhaiBao.DA_KHAI_BAO,
                KhaiBaoLuuTruServiceImpl.tinhTrangThai(han.minusHours(1), han, han.plusDays(2)));
        assertEquals(TrangThaiKhaiBao.CHUA_KHAI_BAO,
                KhaiBaoLuuTruServiceImpl.tinhTrangThai(null, han, han.minusMinutes(1)));
        assertEquals(TrangThaiKhaiBao.QUA_HAN,
                KhaiBaoLuuTruServiceImpl.tinhTrangThai(null, han, han.plusMinutes(1)));
    }

    @Test
    void nhanDienQuocTichVietNam() {
        assertTrue(KhaiBaoLuuTruServiceImpl.laNguoiVietNam("Việt Nam"));
        assertTrue(KhaiBaoLuuTruServiceImpl.laNguoiVietNam("viet nam"));
        assertTrue(KhaiBaoLuuTruServiceImpl.laNguoiVietNam("VN"));
        assertTrue(KhaiBaoLuuTruServiceImpl.laNguoiVietNam(""));
        assertFalse(KhaiBaoLuuTruServiceImpl.laNguoiVietNam("Hàn Quốc"));
        assertFalse(KhaiBaoLuuTruServiceImpl.laNguoiVietNam("United States"));
    }
}
