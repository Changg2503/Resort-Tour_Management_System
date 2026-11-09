package com.dev.backend.service.payment;

import com.dev.backend.config.SepayProperties;
import com.dev.backend.constant.enums.PaymentMethod;
import com.dev.backend.constant.enums.PaymentScope;
import com.dev.backend.constant.enums.PaymentStatus;
import com.dev.backend.entity.DatPhong;
import com.dev.backend.entity.ThanhToan;
import com.dev.backend.repository.ThanhToanRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * [TRACE] UC07 thanh toán SePay — tạo mã/QR &amp; xác thực webhook (dùng chung)
 * [LAYER] Service (payment) + config | [ADR] ADR-001
 * [RULE] PAY-01 (thu 100%), PAY-07 (thu tại quầy), webhook phải có API key
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class ThanhToanFactoryTest {

    @Mock private ThanhToanRepository thanhToanRepository;
    private SepayProperties props;
    private ThanhToanFactory factory;
    private DatPhong dp;

    @BeforeEach
    void setUp() {
        props = new SepayProperties();
        ReflectionTestUtils.setField(props, "paymentCodePrefix", "PN");
        ReflectionTestUtils.setField(props, "accountNumber", "0123456789");
        ReflectionTestUtils.setField(props, "bankCode", "MB");
        ReflectionTestUtils.setField(props, "holdMinutes", 8);
        factory = new ThanhToanFactory(props, thanhToanRepository);
        dp = DatPhong.builder().bookingCode("BK-1").estimatedTotal(new BigDecimal("2160000.40")).build();
        dp.setId("dp-1");
        when(thanhToanRepository.save(any(ThanhToan.class))).thenAnswer(inv -> inv.getArgument(0));
    }

    @Test
    void taoQr_maPNVa8KyTuKhongGayNhamLan_soTienLamTronVnd() {
        ThanhToan tt = factory.taoHoacLayChoDatPhong(dp);

        assertThat(tt.getPaymentCode()).matches("PN[A-HJ-NP-Z2-9]{8}");
        assertThat(tt.getAmount()).isEqualByComparingTo("2160000");
        assertThat(tt.getPaymentScope()).isEqualTo(PaymentScope.ROOM_PREPAID);
        assertThat(tt.getMethod()).isEqualTo(PaymentMethod.BANK_TRANSFER);
    }

    @Test
    void taoQr_daCoMaDangCho_dungLaiMaCu() {
        ThanhToan cu = ThanhToan.builder().paymentCode("PNCU234567").status(PaymentStatus.INITIATED).build();
        when(thanhToanRepository.findFirstByDatPhong_IdAndStatusOrderByCreatedAtDesc("dp-1", PaymentStatus.INITIATED))
                .thenReturn(Optional.of(cu));

        assertThat(factory.taoHoacLayChoDatPhong(dp)).isSameAs(cu);
        verify(thanhToanRepository, never()).save(any());
    }

    @Test
    void cheDoTestAmount_qrChiThuSoTienThu() {
        ReflectionTestUtils.setField(props, "testAmount", 2000L);

        assertThat(factory.taoHoacLayChoDatPhong(dp).getAmount()).isEqualByComparingTo("2000");
    }

    @Test
    void thuTaiQuay_ghiNhanNgayThanhCong() {
        ThanhToan tt = factory.ghiNhanThuTaiQuay(dp, PaymentMethod.CASH);

        assertThat(tt.getStatus()).isEqualTo(PaymentStatus.SUCCEEDED);
        assertThat(tt.getPaidAt()).isNotNull();
        assertThat(tt.getAmount()).isEqualByComparingTo("2160000");
    }

    @Test
    void timMaThanhToan_trongNoiDungChuyenKhoanVietThuong() {
        assertThat(factory.extractPaymentCode(null, "chuyen tien pnabcd2345 cam on")).isEqualTo("PNABCD2345");
        assertThat(factory.extractPaymentCode("PNXYZW7890", "noi dung khac")).isEqualTo("PNXYZW7890");
        assertThat(factory.extractPaymentCode(null, "khong co ma")).isNull();
        assertThat(factory.extractPaymentCode(null, "PNABC12")).isNull();
    }

    @Test
    void phanHoiQr_coSoTienNoiDungVaHanThanhToan() {
        ThanhToan tt = ThanhToan.builder().paymentCode("PNABCD2345").amount(new BigDecimal("2160000"))
                .createdAt(LocalDateTime.of(2026, 10, 31, 10, 0)).datPhong(dp).build();

        var res = factory.toResponse(tt);

        assertThat(res.getQrUrl()).contains("acc=0123456789").contains("bank=MB").contains("amount=2160000").contains("des=PNABCD2345");
        assertThat(res.getExpiresAt()).isEqualTo(LocalDateTime.of(2026, 10, 31, 10, 8));
        assertThat(res.getBookingCode()).isEqualTo("BK-1");
    }

    @Test
    void webhook_chiChapNhanDungApiKey_chuaCauHinhKeyThiTuChoiTatCa() {
        assertThat(props.isValidWebhookAuthorization("Apikey abc")).isFalse();   // chưa cấu hình key

        ReflectionTestUtils.setField(props, "webhookApiKey", "secret-key");
        assertThat(props.isValidWebhookAuthorization("Apikey secret-key")).isTrue();
        assertThat(props.isValidWebhookAuthorization("  Apikey secret-key  ")).isTrue();
        assertThat(props.isValidWebhookAuthorization("Apikey sai-key")).isFalse();
        assertThat(props.isValidWebhookAuthorization("Bearer secret-key")).isFalse();
        assertThat(props.isValidWebhookAuthorization(null)).isFalse();
    }
}
