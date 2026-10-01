package com.dev.backend.phase0;

import com.dev.backend.constant.enums.AuditAction;
import com.dev.backend.entity.NhatKyKiemToan;
import com.dev.backend.repository.NhatKyKiemToanRepository;
import com.dev.backend.service.impl.AuditLogServiceImpl;
import com.dev.backend.support.TestUsers;
import com.dev.backend.util.RequestUtils;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.support.DefaultListableBeanFactory;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * Nền chung (sau sửa BUG-P0-03, commit 0afd45e) — BR-LEGAL-05 (TC-UC02-03, TC-UC03-03): ghi nhật ký kiểm toán.
 * Hành vi mới: không @Transactional lồng; ngoài transaction -> ghi đồng bộ bằng saveAndFlush; trong transaction
 * nghiệp vụ -> ghi SAU afterCompletion (thread riêng), rollback kèm "[rollback]"; lỗi ghi không bao giờ ném ra.
 */
class AuditLogServiceImplTest {

    NhatKyKiemToanRepository repository;
    AuditLogServiceImpl service;

    @BeforeEach
    void setUp() {
        RequestUtils.setTrustForwardedHeaders(false);
        repository = mock(NhatKyKiemToanRepository.class);
        service = new AuditLogServiceImpl(repository, null);   // không có transaction manager -> ghi thẳng
    }

    @AfterEach
    void tearDown() {
        TestUsers.logout();
        RequestContextHolder.resetRequestAttributes();
        RequestUtils.setTrustForwardedHeaders(false);
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.clearSynchronization();
        }
    }

    private NhatKyKiemToan captureSaved() {
        ArgumentCaptor<NhatKyKiemToan> c = ArgumentCaptor.forClass(NhatKyKiemToan.class);
        verify(repository, timeout(3000)).saveAndFlush(c.capture());
        return c.getValue();
    }

    private static void bindRequest(String remoteAddr, String userAgent, String xff) {
        MockHttpServletRequest req = new MockHttpServletRequest();
        req.setRemoteAddr(remoteAddr);
        if (userAgent != null) req.addHeader("User-Agent", userAgent);
        if (xff != null) req.addHeader("X-Forwarded-For", xff);
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(req));
    }

    @SuppressWarnings("unchecked")
    private static ObjectProvider<PlatformTransactionManager> provider(PlatformTransactionManager tm) {
        DefaultListableBeanFactory bf = new DefaultListableBeanFactory();
        bf.registerSingleton("tm", tm);
        return bf.getBeanProvider(PlatformTransactionManager.class);
    }

    // ------------------------------------------------------------------ ghi đồng bộ (ngoài transaction)

    @Test
    @DisplayName("TC-UC03-03 | BR-LEGAL-05 | log() lấy actorId + actorRole từ SecurityContext, IP/UA từ request; ghi bằng saveAndFlush")
    void logTakesActorFromSecurityContext() {
        var admin = TestUsers.principal("ADMIN");
        TestUsers.login(admin);
        bindRequest("203.0.113.9", "JUnit-UA", null);

        service.log(AuditAction.STAFF_CREATE, "NGUOI_DUNG", "t-1", "role=RECEPTIONIST");

        NhatKyKiemToan row = captureSaved();
        assertThat(row.getActorId()).isEqualTo(admin.getId());
        assertThat(row.getActorRole()).isEqualTo("ADMIN");
        assertThat(row.getAction()).isEqualTo(AuditAction.STAFF_CREATE);
        assertThat(row.getTargetType()).isEqualTo("NGUOI_DUNG");
        assertThat(row.getTargetId()).isEqualTo("t-1");
        assertThat(row.getDetail()).isEqualTo("role=RECEPTIONIST");
        assertThat(row.getIpAddress()).isEqualTo("203.0.113.9");
        assertThat(row.getUserAgent()).isEqualTo("JUnit-UA");
        verify(repository, never()).save(any());
    }

    @Test
    @DisplayName("log() khi chưa đăng nhập / ngoài HTTP request (job): actor, IP, UA = null, vẫn ghi")
    void logWithoutContext() {
        service.log(AuditAction.DATA_ERASURE_ESCALATED, "YEU_CAU_DU_LIEU", "r-1", null);
        NhatKyKiemToan row = captureSaved();
        assertThat(row.getActorId()).isNull();
        assertThat(row.getActorRole()).isNull();
        assertThat(row.getIpAddress()).isNull();
        assertThat(row.getUserAgent()).isNull();
        assertThat(row.getDetail()).isNull();
    }

    @Test
    @DisplayName("logAs() dùng actor truyền vào (đăng nhập/đăng ký) kể cả khi SecurityContext có người khác")
    void logAsUsesGivenActor() {
        TestUsers.login(TestUsers.principal("ADMIN"));
        service.logAs("u-42", "GUEST", AuditAction.LOGIN_FAILED, "NGUOI_DUNG", "u-42", "reason=BAD_PASSWORD");
        NhatKyKiemToan row = captureSaved();
        assertThat(row.getActorId()).isEqualTo("u-42");
        assertThat(row.getActorRole()).isEqualTo("GUEST");
        assertThat(row.getAction()).isEqualTo(AuditAction.LOGIN_FAILED);
    }

    @Test
    @DisplayName("BR-LEGAL-05 | detail dài hơn 1000 ký tự bị cắt còn đúng 1000")
    void detailTruncatedTo1000() {
        service.log(AuditAction.IDENTITY_UPDATE, "HO_SO_KHACH", "h-1", "x".repeat(1500));
        assertThat(captureSaved().getDetail()).hasSize(1000);
    }

    @Test
    @DisplayName("detail đúng 1000 ký tự giữ nguyên")
    void detailExactly1000Kept() {
        service.log(AuditAction.IDENTITY_UPDATE, "HO_SO_KHACH", "h-1", "y".repeat(1000));
        assertThat(captureSaved().getDetail()).isEqualTo("y".repeat(1000));
    }

    @Test
    @DisplayName("BUG-P0-03 (đã sửa) | actorId/actorRole/targetType/targetId quá dài bị cắt theo độ dài cột (36/30/50/36)")
    void allColumnsTruncated() {
        service.logAs("a".repeat(50), "R".repeat(40), AuditAction.LOGIN_FAILED, "T".repeat(80), "i".repeat(60), null);
        NhatKyKiemToan row = captureSaved();
        assertThat(row.getActorId()).hasSize(36);
        assertThat(row.getActorRole()).hasSize(30);
        assertThat(row.getTargetType()).hasSize(50);
        assertThat(row.getTargetId()).hasSize(36);
    }

    @Test
    @DisplayName("BR-LEGAL-05 | lỗi saveAndFlush (DB down / Data too long lúc flush) KHÔNG ném ra ngoài")
    void repositoryFailureSwallowed() {
        when(repository.saveAndFlush(any())).thenThrow(new DataAccessResourceFailureException("DB down"));
        assertThatCode(() -> service.log(AuditAction.LOGIN_SUCCESS, "NGUOI_DUNG", "u", null)).doesNotThrowAnyException();
        assertThatCode(() -> service.logAs(null, null, AuditAction.LOGIN_FAILED, "NGUOI_DUNG", null, null)).doesNotThrowAnyException();
    }

    @Test
    @DisplayName("BUG-P0-03 (đã sửa) | có transaction manager: lỗi lúc commit transaction audit cũng không ném ra; ghi trong transaction riêng")
    void commitFailureSwallowed() {
        PlatformTransactionManager tm = mock(PlatformTransactionManager.class);
        TransactionStatus st = mock(TransactionStatus.class);
        when(tm.getTransaction(any())).thenReturn(st);
        doThrow(new DataIntegrityViolationException("Data too long")).when(tm).commit(st);
        AuditLogServiceImpl s = new AuditLogServiceImpl(repository, provider(tm));

        assertThatCode(() -> s.log(AuditAction.LOGIN_SUCCESS, "NGUOI_DUNG", "u", null)).doesNotThrowAnyException();
        verify(repository).saveAndFlush(any());
        verify(tm).getTransaction(any());
    }

    @Test
    @DisplayName("Lớp không còn @Transactional (không mở transaction lồng giữ thêm kết nối DB)")
    void noNestedTransactionalAnnotation() throws Exception {
        assertThat(AuditLogServiceImpl.class.getAnnotation(Transactional.class)).isNull();
        assertThat(AuditLogServiceImpl.class
                .getMethod("log", AuditAction.class, String.class, String.class, String.class)
                .getAnnotation(Transactional.class)).isNull();
    }

    // ------------------------------------------------------------------ trong transaction nghiệp vụ

    private List<TransactionSynchronization> syncs() {
        return TransactionSynchronizationManager.getSynchronizations();
    }

    @Test
    @DisplayName("BR-LEGAL-05 | trong transaction đang hoạt động: CHƯA ghi ngay, chỉ ghi sau afterCompletion(COMMITTED)")
    void insideTransactionWritesAfterCommit() {
        TransactionSynchronizationManager.initSynchronization();
        service.log(AuditAction.STAFF_UPDATE, "NGUOI_DUNG", "t-2", "fields=[fullName]");
        verify(repository, after(200).never()).saveAndFlush(any());
        assertThat(syncs()).hasSize(1);

        syncs().forEach(s -> s.afterCompletion(TransactionSynchronization.STATUS_COMMITTED));
        NhatKyKiemToan row = captureSaved();
        assertThat(row.getDetail()).isEqualTo("fields=[fullName]");
    }

    @Test
    @DisplayName("BR-LEGAL-05 | transaction nghiệp vụ rollback: vẫn ghi audit, detail kèm '[rollback]'")
    void rollbackStillLoggedWithMarker() {
        TransactionSynchronizationManager.initSynchronization();
        service.log(AuditAction.STAFF_STATUS_CHANGE, "NGUOI_DUNG", "t-3", "status=DISABLED");
        service.log(AuditAction.STAFF_ROLE_CHANGE, "NGUOI_DUNG", "t-4", null);
        syncs().forEach(s -> s.afterCompletion(TransactionSynchronization.STATUS_ROLLED_BACK));

        ArgumentCaptor<NhatKyKiemToan> c = ArgumentCaptor.forClass(NhatKyKiemToan.class);
        verify(repository, timeout(3000).times(2)).saveAndFlush(c.capture());
        assertThat(c.getAllValues()).extracting(NhatKyKiemToan::getDetail)
                .containsExactlyInAnyOrder("status=DISABLED [rollback]", "[rollback]");
    }

    @Test
    @DisplayName("Actor/IP được chụp tại thời điểm gọi — ghi sau (thread khác) vẫn đúng dù SecurityContext/request đã bị xóa")
    void contextCapturedAtCallTime() {
        var admin = TestUsers.principal("ADMIN");
        TestUsers.login(admin);
        bindRequest("198.51.100.4", "UA-X", null);
        TransactionSynchronizationManager.initSynchronization();
        service.log(AuditAction.STAFF_CREATE, "NGUOI_DUNG", "t-5", null);

        TestUsers.logout();
        RequestContextHolder.resetRequestAttributes();
        syncs().forEach(s -> s.afterCompletion(TransactionSynchronization.STATUS_COMMITTED));

        NhatKyKiemToan row = captureSaved();
        assertThat(row.getActorId()).isEqualTo(admin.getId());
        assertThat(row.getIpAddress()).isEqualTo("198.51.100.4");
        assertThat(row.getUserAgent()).isEqualTo("UA-X");
    }

    @Test
    @DisplayName("Trong transaction: lỗi ghi sau commit cũng không ném ra afterCompletion")
    void afterCompletionFailureSwallowed() {
        when(repository.saveAndFlush(any())).thenThrow(new DataAccessResourceFailureException("DB down"));
        TransactionSynchronizationManager.initSynchronization();
        service.log(AuditAction.LOGIN_SUCCESS, "NGUOI_DUNG", "u", null);
        assertThatCode(() -> syncs().forEach(s -> s.afterCompletion(TransactionSynchronization.STATUS_COMMITTED)))
                .doesNotThrowAnyException();
        verify(repository, timeout(3000)).saveAndFlush(any());
    }

    // ------------------------------------------------------------------ IP

    @Test
    @DisplayName("IP: bỏ qua X-Forwarded-For khi trust-forwarded-headers=false (chống giả IP)")
    void xffIgnoredByDefault() {
        bindRequest("10.0.0.5", null, "1.2.3.4");
        service.log(AuditAction.LOGIN_SUCCESS, "NGUOI_DUNG", "u", null);
        assertThat(captureSaved().getIpAddress()).isEqualTo("10.0.0.5");
    }

    @Test
    @DisplayName("BUG-P0-04 (đã sửa) | trust-forwarded-headers=true: dùng IP CUỐI của X-Forwarded-For (do proxy tin cậy ghi)")
    void xffUsedWhenTrusted() {
        RequestUtils.setTrustForwardedHeaders(true);
        bindRequest("10.0.0.5", null, "6.6.6.6, 1.2.3.4");
        service.log(AuditAction.LOGIN_SUCCESS, "NGUOI_DUNG", "u", null);
        assertThat(captureSaved().getIpAddress()).isEqualTo("1.2.3.4");
    }

    @Test
    @DisplayName("User-Agent dài > 255 bị cắt còn 255 (khớp cột user_agent)")
    void userAgentTruncated() {
        bindRequest("10.0.0.5", "U".repeat(400), null);
        service.log(AuditAction.LOGIN_SUCCESS, "NGUOI_DUNG", "u", null);
        assertThat(captureSaved().getUserAgent()).hasSize(255);
    }
}
