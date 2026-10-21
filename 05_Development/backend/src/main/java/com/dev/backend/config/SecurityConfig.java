package com.dev.backend.config;

import com.dev.backend.security.CustomUserDetailsService;
import com.dev.backend.security.JwtAuthenticationFilter;
import com.dev.backend.security.RateLimitFilter;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.catalina.connector.Connector;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.tomcat.servlet.TomcatServletWebServerFactory;
import org.springframework.boot.web.server.WebServerFactoryCustomizer;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.ProviderManager;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;

@Configuration
@Slf4j
@EnableWebSecurity
@EnableMethodSecurity   // bat @PreAuthorize tren service/controller
@RequiredArgsConstructor
public class SecurityConfig {

    /** BR-BIZ-01: BCrypt cost >= 12. */
    public static final int BCRYPT_STRENGTH = 12;
    /** BR-LEGAL-07: HSTS 1 năm. */
    private static final long HSTS_MAX_AGE_SECONDS = 31_536_000L;

    private final JwtAuthenticationFilter jwtAuthenticationFilter;
    private final RateLimitFilter rateLimitFilter;
    private final CustomUserDetailsService customUserDetailsService;

    @Value("${app.cors.allowed-origins}")
    private String allowedOrigins;

    /** BR-LEGAL-07: true ở profile prod -> ép HTTPS (redirect) + HSTS. */
    @Value("${app.security.require-https:false}")
    private boolean requireHttps;

    /** Cổng HTTP phụ (chỉ để redirect sang HTTPS) — tùy chọn, xem application-prod.yml. */
    @Value("${app.security.http-redirect-port:0}")
    private int httpRedirectPort;

    @Value("${server.port:8080}")
    private int serverPort;

    private static final String[] PUBLIC_ENDPOINTS = {
            "/api/auth/**",
            "/api/weather/**",
            "/api/webhooks/**",          // SePay — xác thực bằng API Key trong SepayWebhookController
            "/v3/api-docs/**",
            "/swagger-ui/**",
            "/swagger-ui.html",
            "/actuator/health"
    };

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder(BCRYPT_STRENGTH);
    }

    /**
     * Dung DaoAuthenticationProvider tuong minh thay vi AuthenticationConfiguration:
     * ro rang hon va tranh phu thuoc vao bean UserDetailsService duoc do tim tu dong.
     */
    @Bean
    public AuthenticationManager authenticationManager(PasswordEncoder passwordEncoder) {
        DaoAuthenticationProvider provider =
                new DaoAuthenticationProvider(customUserDetailsService);
        provider.setPasswordEncoder(passwordEncoder);
        return new ProviderManager(provider);
    }

    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration configuration = new CorsConfiguration();
        List<String> origins = allowedOrigins == null ? List.of() : Arrays.stream(allowedOrigins.split(","))
                .map(String::trim)
                .filter(o -> !o.isEmpty())
                .toList();
        // W1-m3: "*" + allowCredentials = mọi origin đọc được response kèm cookie refresh_token (lộ access token)
        boolean wildcard = origins.stream().anyMatch(o -> o.contains("*"));
        if (wildcard && requireHttps) {
            throw new IllegalStateException("app.cors.allowed-origins không được chứa '*' ở môi trường production "
                    + "(cookie refresh_token gửi kèm credentials) — đặt APP_CORS_ALLOWED_ORIGINS là danh sách domain FE");
        }
        if (wildcard) {
            log.warn("CORS: app.cors.allowed-origins chứa '*' -> TẮT allowCredentials (cookie refresh không dùng được "
                    + "từ origin khác). Hãy khai báo danh sách origin cụ thể.");
            configuration.setAllowedOriginPatterns(origins);
        } else {
            configuration.setAllowedOrigins(origins);
        }
        configuration.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        configuration.setAllowedHeaders(List.of("*"));
        configuration.setExposedHeaders(List.of("Authorization", "Retry-After"));
        configuration.setAllowCredentials(!wildcard);   // BR-BIZ-03: cookie refresh_token chỉ với origin tin cậy
        configuration.setMaxAge(3600L);

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", configuration);
        return source;
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
                .csrf(AbstractHttpConfigurer::disable)
                .cors(cors -> cors.configurationSource(corsConfigurationSource()))
                .sessionManagement(session ->
                        session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                // Chưa đăng nhập / token hết hạn -> 401 (FE dựa vào 401 để gọi /api/auth/refresh);
                // đã đăng nhập nhưng thiếu quyền -> 403. Body theo chuẩn BaseResponse.
                .exceptionHandling(ex -> ex
                        .authenticationEntryPoint((req, res, e) ->
                                writeJson(res, 401, "Bạn chưa đăng nhập hoặc phiên đã hết hạn"))
                        .accessDeniedHandler((req, res, e) ->
                                writeJson(res, 403, "Bạn không có quyền thực hiện thao tác này")))
                .authorizeHttpRequests(authorize -> authorize
                        .requestMatchers(HttpMethod.OPTIONS, "/**").permitAll()
                        .requestMatchers(PUBLIC_ENDPOINTS).permitAll()
                        // Khach vang lai xem duoc catalog phong / tour / thuc don (ca GET va POST /filter)
                        .requestMatchers(
                                "/api/hang-phong/filter",
                                "/api/tours/filter",
                                "/api/mon-an/filter").permitAll()
                        .requestMatchers(HttpMethod.GET,
                                "/api/hang-phong/**",
                                "/api/tours/**",
                                "/api/mon-an/**",
                                "/api/ban-an/zones").permitAll()
                        // PAY-08: khach khong co tai khoan van dat phong / tour va thanh toan 100% qua SePay.
                        // Trang thai thanh toan dung paymentCode ngau nhien lam "ve" (response khong co PII);
                        // tra cuu don can ma don + email. Cac endpoint nay da bi RateLimitFilter gioi han.
                        .requestMatchers(HttpMethod.POST, "/api/dat-phong", "/api/dat-tour", "/api/dat-ban").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/thanh-toan/*").permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/thanh-toan/*/kiem-tra", "/api/thanh-toan/*/huy",
                                "/api/tra-cuu-don").permitAll()
                        .anyRequest().authenticated()
                );

        // BR-LEGAL-07: prod ép HTTPS — request HTTP bị redirect sang HTTPS, response HTTPS có HSTS
        if (requireHttps) {
            if (httpRedirectPort > 0) {
                http.portMapper(pm -> pm.http(httpRedirectPort).mapsTo(serverPort));
            }
            http.redirectToHttps(Customizer.withDefaults());
            http.headers(h -> h.httpStrictTransportSecurity(hsts -> hsts
                    .includeSubDomains(true)
                    .maxAgeInSeconds(HSTS_MAX_AGE_SECONDS)));
        }

        // BAT BUOC: thieu dong nay thi toan bo JWT khong co tac dung
        http.addFilterBefore(jwtAuthenticationFilter, UsernamePasswordAuthenticationFilter.class);
        // BR-TECH-01: rate limit chạy trước xác thực JWT
        http.addFilterBefore(rateLimitFilter, JwtAuthenticationFilter.class);

        return http.build();
    }

    /**
     * 2 filter trên là @Component nên Spring Boot sẽ tự đăng ký thêm vào servlet filter chain;
     * tắt đăng ký đó để filter chỉ chạy 1 lần trong Spring Security chain (đúng thứ tự).
     */
    @Bean
    public FilterRegistrationBean<RateLimitFilter> rateLimitFilterRegistration(RateLimitFilter filter) {
        FilterRegistrationBean<RateLimitFilter> reg = new FilterRegistrationBean<>(filter);
        reg.setEnabled(false);
        return reg;
    }

    @Bean
    public FilterRegistrationBean<JwtAuthenticationFilter> jwtFilterRegistration(JwtAuthenticationFilter filter) {
        FilterRegistrationBean<JwtAuthenticationFilter> reg = new FilterRegistrationBean<>(filter);
        reg.setEnabled(false);
        return reg;
    }

    /**
     * BR-LEGAL-07 (tùy chọn, prod): mở thêm cổng HTTP chỉ để redirect sang cổng HTTPS chính,
     * tránh việc client gõ http:// bị lỗi kết nối. Chỉ bật khi require-https=true và http-redirect-port > 0.
     */
    @Bean
    public WebServerFactoryCustomizer<TomcatServletWebServerFactory> httpRedirectConnector() {
        return factory -> {
            if (!requireHttps || httpRedirectPort <= 0 || httpRedirectPort == serverPort) return;
            Connector connector = new Connector();
            connector.setScheme("http");
            connector.setSecure(false);
            connector.setPort(httpRedirectPort);
            connector.setRedirectPort(serverPort);
            factory.addAdditionalConnectors(connector);
        };
    }

    private static void writeJson(HttpServletResponse res, int status, String msg) throws IOException {
        res.setStatus(status);
        res.setContentType(MediaType.APPLICATION_JSON_VALUE);
        res.setCharacterEncoding(StandardCharsets.UTF_8.name());
        res.getWriter().write("{\"code\":" + status + ",\"msg\":\"" + msg + "\"}");
    }
}
