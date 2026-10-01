package com.dev.backend.devA;

import com.dev.backend.constant.enums.AuditAction;
import com.dev.backend.constant.enums.BookingStatus;
import com.dev.backend.constant.enums.UserStatus;
import com.dev.backend.dto.request.DatPhongCreateRequest;
import com.dev.backend.entity.DatPhong;
import com.dev.backend.entity.NguoiDung;
import com.dev.backend.exception.customize.CommonException;
import com.dev.backend.repository.*;
import com.dev.backend.security.CustomUserDetails;
import com.dev.backend.security.crypto.CryptoService;
import com.dev.backend.service.AuditLogService;
import com.dev.backend.service.ConsentService;
import com.dev.backend.service.impl.DatPhongServiceImpl;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/** Wave 3 — W1-C1 (IDOR ghi) + W1-M4 (IDOR đọc) trên đơn đặt phòng: chỉ chủ đơn hoặc RECEPTIONIST/MANAGER/ADMIN. */
class DatPhongIdorDevATest {

    private static final String OWNER = "owner-1";

    private DatPhongRepository datPhongRepo;
    private AuditLogService audit;
    private CryptoService crypto;
    private DatPhongServiceImpl service;
    private NguoiDung owner;

    @BeforeEach
    void setUp() {
        datPhongRepo = mock(DatPhongRepository.class);
        audit = mock(AuditLogService.class);
        crypto = mock(CryptoService.class);
        when(crypto.decryptToString(any())).thenReturn("079123456789");
        service = new DatPhongServiceImpl(datPhongRepo, mock(HangPhongRepository.class), mock(PhongRepository.class),
                mock(ChiTietDatPhongRepository.class), mock(NguoiDungRepository.class),
                mock(KhaiBaoLuuTruRepository.class), crypto, mock(ConsentService.class), audit);
        owner = new NguoiDung();
        owner.setId(OWNER);
        when(datPhongRepo.save(any(DatPhong.class))).thenAnswer(i -> i.getArgument(0));
    }

    @AfterEach
    void clear() {
        SecurityContextHolder.clearContext();
    }

    private DatPhong booking(String id, NguoiDung user, BookingStatus status) {
        DatPhong dp = DatPhong.builder().bookingCode("BK-" + id).nguoiDung(user).contactName("A")
                .checkInDate(LocalDate.now()).checkOutDate(LocalDate.now().plusDays(1)).status(status).build();
        dp.setId(id);
        when(datPhongRepo.findById(id)).thenReturn(Optional.of(dp));
        return dp;
    }

    private static void loginAs(String id, String role) {
        CustomUserDetails cud = new CustomUserDetails(id, id + "@x.vn", "h", UserStatus.ACTIVE,
                List.of(new SimpleGrantedAuthority("ROLE_" + role)), false);
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(cud, null, cud.getAuthorities()));
    }

    private static DatPhongCreateRequest editRequest() {
        DatPhongCreateRequest r = new DatPhongCreateRequest();
        r.setContactName("B");
        r.setCheckInDate(LocalDate.now());
        r.setCheckOutDate(LocalDate.now().plusDays(2));
        r.setNumAdults(1);
        r.setNumChildren(0);
        return r;
    }

    /** 5 thao tác trên đơn (đọc + 4 ghi) theo id. */
    private Map<String, Executable> actions(String id) {
        return Map.of(
                "GET /{id}", () -> service.layChiTietDatPhong(id),
                "cancel", () -> service.huyDatPhongWithPolicy(id),
                "sua-pending", () -> service.suaDatPhongPending(id, editRequest()),
                "check-out-guest", () -> service.checkOutLuuTru(id),
                "thanh-toan-coc", () -> service.thanhToanCoc(id));
    }

    private static void assertForbidden(Executable e) {
        assertThatThrownBy(e::execute)
                .isInstanceOf(CommonException.class)
                .satisfies(t -> assertThat(((CommonException) t).getHttpStatus()).isEqualTo(HttpStatus.FORBIDDEN));
    }

    @Test
    void khachKhac_FnbStaff_TourGuide_chuaDangNhap_403_khongDoiDuLieu() {
        DatPhong dp = booking("dp-1", owner, BookingStatus.PENDING);
        for (String role : List.of("GUEST", "FNB_STAFF", "TOUR_GUIDE")) {
            loginAs("other-" + role, role);
            actions("dp-1").forEach((name, action) -> assertForbidden(action));
        }
        SecurityContextHolder.clearContext();                       // thanh-toan-coc là permitAll ở SecurityConfig
        actions("dp-1").forEach((name, action) -> assertForbidden(action));

        assertThat(dp.getStatus()).isEqualTo(BookingStatus.PENDING);
        assertThat(dp.getContactName()).isEqualTo("A");
        verify(datPhongRepo, never()).save(any());
    }

    @Test
    void chuDon_thaoTacDuoc() {
        loginAs(OWNER, "GUEST");
        booking("dp-1", owner, BookingStatus.PENDING);
        assertThat(service.layChiTietDatPhong("dp-1").getId()).isEqualTo("dp-1");
        assertThat(service.suaDatPhongPending("dp-1", editRequest()).getContactName()).isEqualTo("B");
        assertThat(service.thanhToanCoc("dp-1").getStatus()).isEqualTo(BookingStatus.CONFIRMED);

        booking("dp-2", owner, BookingStatus.CHECKED_IN);
        assertThat(service.checkOutLuuTru("dp-2").getStatus()).isEqualTo(BookingStatus.CHECKED_OUT);
        booking("dp-3", owner, BookingStatus.CONFIRMED);
        assertThat(service.huyDatPhongWithPolicy("dp-3").getStatus()).isEqualTo(BookingStatus.CANCELLED);
    }

    @Test
    void nhanVienLeTanQuanLyAdmin_thaoTacMoiDon() {
        for (String role : List.of("RECEPTIONIST", "MANAGER", "ADMIN")) {
            loginAs("staff-" + role, role);
            booking("dp-" + role, owner, BookingStatus.PENDING);
            assertThat(service.layChiTietDatPhong("dp-" + role).getId()).isEqualTo("dp-" + role);
            assertThat(service.thanhToanCoc("dp-" + role).getStatus()).isEqualTo(BookingStatus.CONFIRMED);
        }
    }

    @Test
    void donKhachVangLai_chiNhanVienXacNhanCoc() {
        booking("dp-anon", null, BookingStatus.PENDING);
        loginAs("guest-x", "GUEST");
        assertForbidden(() -> service.thanhToanCoc("dp-anon"));
        loginAs("rec-1", "RECEPTIONIST");
        assertThat(service.thanhToanCoc("dp-anon").getStatus()).isEqualTo(BookingStatus.CONFIRMED);
    }

    @Test
    void nhanVienXemDonCoSoGiayTo_auditIdentityView_chuDonThiKhong() {
        DatPhong dp = booking("dp-1", owner, BookingStatus.CONFIRMED);
        dp.setIdNumberEncrypted(new byte[]{1, 2, 3});

        loginAs(OWNER, "GUEST");
        service.layChiTietDatPhong("dp-1");
        verify(audit, never()).log(eq(AuditAction.IDENTITY_VIEW), anyString(), anyString(), any());

        loginAs("rec-1", "RECEPTIONIST");
        service.layChiTietDatPhong("dp-1");
        verify(audit).log(eq(AuditAction.IDENTITY_VIEW), eq("DAT_PHONG"), eq("dp-1"), anyString());
    }
}
