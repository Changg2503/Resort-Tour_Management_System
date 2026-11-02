package com.dev.backend.service.impl;

import com.dev.backend.config.SepayProperties;
import com.dev.backend.constant.enums.BookingStatus;
import com.dev.backend.constant.enums.PaymentStatus;
import com.dev.backend.dto.request.SepayWebhookPayload;
import com.dev.backend.dto.request.TraCuuDonRequest;
import com.dev.backend.dto.response.SepayTransactionListResponse;
import com.dev.backend.dto.response.ThanhToanResponse;
import com.dev.backend.entity.DatPhong;
import com.dev.backend.entity.ThanhToan;
import com.dev.backend.exception.customize.CommonException;
import com.dev.backend.repository.DatPhongRepository;
import com.dev.backend.repository.DatTourRepository;
import com.dev.backend.repository.ThanhToanRepository;
import com.dev.backend.service.AuditLogService;
import com.dev.backend.service.payment.PaymentConfirmer;
import com.dev.backend.service.payment.PaymentExpirer;
import com.dev.backend.service.payment.SepayApiClient;
import com.dev.backend.service.payment.ThanhToanFactory;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.http.HttpStatus;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * [TRACE] UC07 thanh toán · PAY-10 tra cứu đơn — dùng chung M2/M4
 * [LAYER] Service | [ADR] ADR-001
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class ThanhToanServiceImplTest {

    @Mock private ThanhToanRepository thanhToanRepository;
    @Mock private DatPhongRepository datPhongRepository;
    @Mock private DatTourRepository datTourRepository;
    @Mock private ThanhToanFactory thanhToanFactory;
    @Mock private PaymentConfirmer paymentConfirmer;
    @Mock private PaymentExpirer paymentExpirer;
    @Mock private SepayApiClient sepayApiClient;
    @Mock private SepayProperties sepayProperties;
    @Mock private AuditLogService auditLogService;

    @InjectMocks private ThanhToanServiceImpl service;

    private ThanhToan tt;

    @BeforeEach
    void setUp() {
        tt = ThanhToan.builder().paymentCode("PNABCD2345").amount(new BigDecimal("2160000")).status(PaymentStatus.INITIATED).build();
        when(thanhToanRepository.findByPaymentCode("PNABCD2345")).thenReturn(Optional.of(tt));
        when(thanhToanFactory.timTheoMa("PNABCD2345"))
                .thenAnswer(inv -> Optional.of(ThanhToanResponse.builder().paymentCode("PNABCD2345").status(tt.getStatus()).build()));
        when(thanhToanFactory.extractPaymentCode(any(), any())).thenAnswer(inv -> {
            List<Object> flat = new java.util.ArrayList<>();
            for (Object a : inv.getArguments()) {
                if (a instanceof Object[] arr) flat.addAll(java.util.Arrays.asList(arr)); else flat.add(a);
            }
            for (Object s : flat) if (s != null && s.toString().toUpperCase().contains("PNABCD2345")) return "PNABCD2345";
            return null;
        });
    }

    @Test
    void webhook_tienRa_boQua() {
        service.xuLyWebhook(payload("out", 2160000L, "PNABCD2345"), "{}");

        verify(paymentConfirmer, never()).confirm(anyString(), any(), anyString(), any());
    }

    @Test
    void webhook_khongCoMaTrongNoiDung_boQua() {
        service.xuLyWebhook(payload("in", 2160000L, "chuyen tien"), "{}");

        verify(paymentConfirmer, never()).confirm(anyString(), any(), anyString(), any());
    }

    @Test
    void webhook_tienVaoCoMa_chuyenChoPaymentConfirmerKemIdGiaoDich() {
        service.xuLyWebhook(payload("in", 2160000L, "TT PNABCD2345"), "{raw}");

        verify(paymentConfirmer).confirm("PNABCD2345", BigDecimal.valueOf(2160000L), "SEPAY-99", "{raw}");
    }

    @Test
    void kiemTra_cheDoMockDev_xacNhanQuaPaymentConfirmer() {
        when(sepayProperties.isMockSuccess()).thenReturn(true);

        service.kiemTraQuaSepay(" pnabcd2345 ");

        verify(paymentConfirmer).confirm(eq("PNABCD2345"), eq(new BigDecimal("2160000")), eq("MOCK-PNABCD2345"), eq(null));
    }

    @Test
    void kiemTra_doiSoatSePayApi_timThayGiaoDichKhopMa() {
        when(sepayApiClient.layGiaoDichGanDay()).thenReturn(List.of(
                new SepayTransactionListResponse.Transaction("1", "khac", "50000.00", null),
                new SepayTransactionListResponse.Transaction("2", "TT PNABCD2345", "2160000.00", null)));

        service.kiemTraQuaSepay("PNABCD2345");

        verify(paymentConfirmer).confirm("PNABCD2345", new BigDecimal("2160000.00"), "SEPAY-2", null);
    }

    @Test
    void boDon_daThanhToan_bi409() {
        tt.setStatus(PaymentStatus.SUCCEEDED);

        assertThatThrownBy(() -> service.huyDonChuaThanhToan("PNABCD2345"))
                .isInstanceOfSatisfying(CommonException.class, ex -> assertThat(ex.getHttpStatus()).isEqualTo(HttpStatus.CONFLICT));
        verify(paymentExpirer, never()).cancelByCustomer(anyString());
    }

    @Test
    void traCuuDon_saiEmail_cungThongBaoNhuSaiMa_khongLoDonTonTai() {
        DatPhong dp = DatPhong.builder().bookingCode("BK-1").contactEmail("dung@test.vn").status(BookingStatus.CONFIRMED).build();
        when(datPhongRepository.findByBookingCode("BK-1")).thenReturn(Optional.of(dp));

        String saiEmail = messageOf(() -> service.traCuuDon(new TraCuuDonRequest("bk-1", "sai@test.vn")));
        String saiMa = messageOf(() -> service.traCuuDon(new TraCuuDonRequest("BK-KHONGCO", "dung@test.vn")));

        assertThat(saiEmail).isEqualTo(saiMa);
    }

    @Test
    void traCuuDon_dungMaVaEmail_cheTenVaSoDienThoai() {
        DatPhong dp = DatPhong.builder().bookingCode("BK-1").contactEmail("Dung@Test.vn").contactName("Nguyễn Gia Hân")
                .contactPhone("0912000001").numAdults(2).numChildren(1).status(BookingStatus.CONFIRMED).build();
        when(datPhongRepository.findByBookingCode("BK-1")).thenReturn(Optional.of(dp));

        var res = service.traCuuDon(new TraCuuDonRequest(" bk-1 ", "dung@test.vn"));

        assertThat(res.getContactNameMasked()).isEqualTo("N***** G** H**");
        assertThat(res.getContactPhoneMasked()).isEqualTo("09******01");
        assertThat(res.getSoKhach()).isEqualTo(3);
        assertThat(res.getPaymentCode()).isNull();
    }

    private static SepayWebhookPayload payload(String type, Long amount, String content) {
        SepayWebhookPayload p = new SepayWebhookPayload();
        p.setId(99L);
        p.setTransferType(type);
        p.setTransferAmount(amount);
        p.setContent(content);
        return p;
    }

    private static String messageOf(org.assertj.core.api.ThrowableAssert.ThrowingCallable call) {
        try {
            call.call();
        } catch (Throwable t) {
            return t.getMessage();
        }
        return null;
    }
}
