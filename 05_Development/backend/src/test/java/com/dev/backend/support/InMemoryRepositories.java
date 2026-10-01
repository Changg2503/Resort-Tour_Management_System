package com.dev.backend.support;

import com.dev.backend.constant.enums.UserStatus;
import com.dev.backend.entity.DatPhong;
import com.dev.backend.entity.HoSoKhach;
import com.dev.backend.entity.NguoiDung;
import com.dev.backend.entity.RefreshToken;
import org.mockito.Mockito;
import org.springframework.beans.factory.annotation.AnnotatedBeanDefinition;
import org.springframework.beans.factory.config.BeanDefinition;
import org.springframework.beans.factory.support.BeanDefinitionRegistry;
import org.springframework.beans.factory.support.RootBeanDefinition;
import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.ClassPathScanningCandidateComponentProvider;
import org.springframework.context.annotation.ImportBeanDefinitionRegistrar;
import org.springframework.core.ResolvableType;
import org.springframework.core.type.AnnotationMetadata;
import org.springframework.core.type.filter.AssignableTypeFilter;
import org.springframework.data.repository.Repository;
import org.springframework.util.ClassUtils;

import java.beans.Introspector;
import java.time.LocalDateTime;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;

/**
 * Đăng ký MỌI interface repository trong com.dev.backend.repository thành bean Mockito mock chạy trên {@link InMemoryStore}
 * (thay cho Spring Data JPA + MySQL). Repository mới do dev thêm cũng tự được đăng ký.
 * <p>
 * Handler dựng sẵn cho các @Query của nền chung: RefreshTokenRepository.revokeAllByUserId / deleteExpired,
 * NguoiDungRepository.findForUpdateByEmail / lockActiveAdmins (wave 2).
 * Test có thể đăng ký thêm: {@code store.handle(XRepository.class, "method", args -> ...)}.
 */
public class InMemoryRepositories implements ImportBeanDefinitionRegistrar {

    public static final String REPOSITORY_PACKAGE = "com.dev.backend.repository";
    public static final String STORE_BEAN = "inMemoryStore";


    @Override
    public void registerBeanDefinitions(AnnotationMetadata metadata, BeanDefinitionRegistry registry) {
        InMemoryStore store = new InMemoryStore();
        RootBeanDefinition storeDef = new RootBeanDefinition(InMemoryStore.class, () -> store);
        registry.registerBeanDefinition(STORE_BEAN, storeDef);

        ClassPathScanningCandidateComponentProvider scanner = new ClassPathScanningCandidateComponentProvider(false) {
            @Override
            protected boolean isCandidateComponent(AnnotatedBeanDefinition bd) {
                return bd.getMetadata().isInterface() && bd.getMetadata().isIndependent();
            }
        };
        scanner.addIncludeFilter(new AssignableTypeFilter(Repository.class));
        for (BeanDefinition bd : scanner.findCandidateComponents(REPOSITORY_PACKAGE)) {
            Class<?> repo = ClassUtils.resolveClassName(Objects.requireNonNull(bd.getBeanClassName()), getClass().getClassLoader());
            Class<?> entity = ResolvableType.forClass(repo).as(Repository.class).getGeneric(0).resolve(Object.class);
            Map<String, Function<Object[], Object>> handlers =
                    store.handlers.computeIfAbsent(repo.getSimpleName(), k -> new ConcurrentHashMap<>());
            installDefaultHandlers(store, repo, handlers);
            Object mock = Mockito.mock(repo, Mockito.withSettings()
                    .name(repo.getSimpleName())
                    .defaultAnswer(new InMemoryRepositoryAnswer(repo, entity, store, handlers)));
            @SuppressWarnings({"unchecked", "rawtypes"})
            RootBeanDefinition def = new RootBeanDefinition((Class) repo, () -> mock);
            def.setPrimary(false);
            registry.registerBeanDefinition(Introspector.decapitalize(repo.getSimpleName()), def);
        }
    }

    /** @Query của Phase 0 được mô phỏng thủ công. */
    private static void installDefaultHandlers(InMemoryStore currentStore, Class<?> repo, Map<String, Function<Object[], Object>> h) {
        h.clear();
        if (repo.getSimpleName().equals("NguoiDungRepository")) {
            // @Lock(PESSIMISTIC_WRITE) — bộ nhớ không có khóa, chỉ mô phỏng kết quả truy vấn (wave 2, commit 0afd45e)
            h.put("findForUpdateByEmail", a -> currentStore.all(NguoiDung.class).stream()
                    .filter(u -> a[0] != null && a[0].equals(u.getEmail())).findFirst());
            h.put("lockActiveAdmins", a -> currentStore.all(NguoiDung.class).stream()
                    .filter(u -> u.getStatus() == UserStatus.ACTIVE
                            && u.getRoles() != null && u.getRoles().stream().anyMatch(r -> "ADMIN".equals(r.getCode())))
                    .distinct().toList());
        }
        if (repo.getSimpleName().equals("HoSoKhachRepository")) {
            // UC05 / BR-LEGAL-08 (Dev A, wave 2): mô phỏng JPQL findUserIdsWithExpiredIdDocument(cutoff, uploadedBefore, checkedOut, activeStatuses)
            h.put("findUserIdsWithExpiredIdDocument", a -> {
                java.time.LocalDate cutoff = (java.time.LocalDate) a[0];
                LocalDateTime uploadedBefore = (LocalDateTime) a[1];
                Object checkedOut = a[2];
                java.util.Collection<?> active = (java.util.Collection<?>) a[3];
                java.util.List<String> out = new java.util.ArrayList<>();
                for (HoSoKhach hs : currentStore.all(HoSoKhach.class)) {
                    if (hs.getIdDocumentImageUrl() == null || hs.getNguoiDung() == null) continue;
                    if (hs.getIdDocumentUploadedAt() != null && !hs.getIdDocumentUploadedAt().isBefore(uploadedBefore)) continue;
                    String uid = hs.getNguoiDung().getId();
                    java.util.List<DatPhong> bookings = currentStore.all(DatPhong.class).stream()
                            .filter(d -> d.getNguoiDung() != null && uid.equals(d.getNguoiDung().getId())).toList();
                    boolean anyCheckedOut = bookings.stream().anyMatch(d -> d.getStatus() == checkedOut);
                    boolean blocking = bookings.stream().anyMatch(d -> active.contains(d.getStatus())
                            || (d.getStatus() == checkedOut && d.getCheckOutDate() != null && d.getCheckOutDate().isAfter(cutoff)));
                    if (anyCheckedOut && !blocking) out.add(uid);
                }
                return out;
            });
        }
        if (repo.getSimpleName().equals("RefreshTokenRepository")) {
            h.put("revokeAllByUserId", a -> {
                String userId = (String) a[0];
                LocalDateTime now = (LocalDateTime) a[1];
                int n = 0;
                for (RefreshToken t : currentStore.all(RefreshToken.class)) {
                    if (t.getNguoiDung() != null && userId.equals(t.getNguoiDung().getId()) && t.getRevokedAt() == null) {
                        t.setRevokedAt(now);
                        n++;
                    }
                }
                return n;
            });
            h.put("deleteExpired", a -> {
                LocalDateTime before = (LocalDateTime) a[0];
                int n = 0;
                for (RefreshToken t : currentStore.all(RefreshToken.class)) {
                    if (t.getExpiresAt() != null && t.getExpiresAt().isBefore(before)) {
                        currentStore.remove(t);
                        n++;
                    }
                }
                return n;
            });
        }
    }

    /** Gọi trước mỗi test: xóa dữ liệu, xóa stub + lịch sử gọi Mockito, khôi phục handler mặc định. */
    public static void resetAll(ApplicationContext ctx) {
        InMemoryStore store = ctx.getBean(STORE_BEAN, InMemoryStore.class);
        store.clear();
        for (String name : ctx.getBeanNamesForType(Repository.class)) {
            Object bean = ctx.getBean(name);
            if (Mockito.mockingDetails(bean).isMock()) {
                Mockito.reset(bean);
            }
        }
        store.handlers.forEach((repoName, h) -> {
            try {
                installDefaultHandlers(store, Class.forName(REPOSITORY_PACKAGE + "." + repoName), h);
            } catch (ClassNotFoundException e) {
                h.clear();
            }
        });
    }
}
