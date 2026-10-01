package com.dev.backend.support;

import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import org.mockito.Mockito;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.*;
import org.springframework.context.support.PropertySourcesPlaceholderConfigurer;
import org.springframework.core.type.classreading.MetadataReader;
import org.springframework.core.type.classreading.MetadataReaderFactory;
import org.springframework.core.type.filter.TypeFilter;
import org.springframework.data.jpa.repository.config.EnableJpaAuditing;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.web.servlet.config.annotation.EnableWebMvc;

import java.io.IOException;

/**
 * Ngữ cảnh Spring "toàn ứng dụng trừ CSDL" cho test API (thay @WebMvcTest/@SpringBootTest — không có trong .m2 offline,
 * và không có MySQL/H2):
 * <ul>
 *   <li>Quét TOÀN BỘ com.dev.backend (controller, service, security, config, mapper, filter, interceptor...) như ứng dụng thật
 *       -> test không phụ thuộc tên lớp/constructor của dev, chỉ phụ thuộc URL/JSON trong API contract.</li>
 *   <li>Repository -> mock Mockito chạy trên {@link InMemoryStore} ({@link InMemoryRepositories}).</li>
 *   <li>Cấu hình: application.yml của main + ghi đè src/test/resources/application-test.yml.</li>
 *   <li>EmailService -> {@link RecordingEmailService} (@Primary) để kiểm tra email + bật/tắt dev mode.</li>
 *   <li>@Transactional KHÔNG có hiệu lực (không có transaction manager thật) — không test rollback ở đây.</li>
 * </ul>
 */
@Configuration
@EnableWebMvc
@ComponentScan(basePackages = "com.dev.backend",
        excludeFilters = {
                @ComponentScan.Filter(type = FilterType.CUSTOM, classes = NoDbTestApplication.ExcludeTestAndBootClasses.class)
        })
@PropertySource(value = "classpath:application.yml", factory = YamlPropertySourceFactory.class, encoding = "UTF-8")
@PropertySource(value = "classpath:application-test.yml", factory = YamlPropertySourceFactory.class, encoding = "UTF-8")
@Import(InMemoryRepositories.class)
public class NoDbTestApplication {

    @Bean
    static PropertySourcesPlaceholderConfigurer propertySourcesPlaceholderConfigurer() {
        return new PropertySourcesPlaceholderConfigurer();
    }

    @Bean
    @Primary
    RecordingEmailService recordingEmailService() {
        return new RecordingEmailService();
    }

    /**
     * EntityManager giả: createQuery/createNativeQuery/... trả Query giả (setParameter trả chính nó, executeUpdate = 0,
     * getResultList = rỗng) để code dùng JPQL/bulk update không NPE — KHÔNG thực thi truy vấn (in cảnh báo [InMemoryRepo]).
     */
    static EntityManager fakeEntityManager() {
        return Mockito.mock(EntityManager.class, inv -> {
            Class<?> rt = inv.getMethod().getReturnType();
            if (jakarta.persistence.Query.class.isAssignableFrom(rt)
                    || jakarta.persistence.StoredProcedureQuery.class.isAssignableFrom(rt)) {
                System.err.println("[InMemoryRepo] EntityManager." + inv.getMethod().getName() + "("
                        + (inv.getArguments().length > 0 ? inv.getArguments()[0] : "") + ") không được thực thi trong test");
                return Mockito.mock(rt, Mockito.RETURNS_SELF);
            }
            return Mockito.RETURNS_DEFAULTS.answer(inv);
        });
    }

    /** Cho @PersistenceContext (BaseServiceImpl...) -> shared EntityManager lấy từ fakeEntityManager. */
    @Bean
    EntityManagerFactory entityManagerFactory() {
        EntityManagerFactory emf = Mockito.mock(EntityManagerFactory.class);
        EntityManager em = fakeEntityManager();
        Mockito.when(emf.createEntityManager()).thenReturn(em);
        Mockito.when(emf.createEntityManager(Mockito.anyMap())).thenReturn(em);
        return emf;
    }

    @Bean
    @Primary
    EntityManager entityManager() {
        return fakeEntityManager();
    }

    @Bean
    PlatformTransactionManager transactionManager() {
        return Mockito.mock(PlatformTransactionManager.class);
    }

    @Bean
    JdbcTemplate jdbcTemplate() {
        return Mockito.mock(JdbcTemplate.class);
    }

    @Bean
    NamedParameterJdbcTemplate namedParameterJdbcTemplate() {
        return Mockito.mock(NamedParameterJdbcTemplate.class);
    }

    /** Spring Boot 4 cung cấp JsonMapper (Jackson 3) — mô phỏng cho code nào inject nó. */
    @Bean
    tools.jackson.databind.json.JsonMapper jsonMapper() {
        return tools.jackson.databind.json.JsonMapper.builder().findAndAddModules().build();
    }

    /** Không quét: lớp test (target/test-classes), lớp @SpringBootApplication, cấu hình JPA thật. */
    public static class ExcludeTestAndBootClasses implements TypeFilter {
        @Override
        public boolean match(MetadataReader reader, MetadataReaderFactory factory) throws IOException {
            String url = reader.getResource().getURL().toString();
            if (url.contains("/test-classes/")) return true;
            var ann = reader.getAnnotationMetadata();
            return ann.hasAnnotation(SpringBootApplication.class.getName())
                    || ann.hasAnnotation(EnableAutoConfiguration.class.getName())
                    || ann.hasAnnotation(EnableJpaRepositories.class.getName())
                    || ann.hasAnnotation(EnableJpaAuditing.class.getName());
        }
    }
}
