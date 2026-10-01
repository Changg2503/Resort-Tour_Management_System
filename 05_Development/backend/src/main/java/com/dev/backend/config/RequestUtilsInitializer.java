package com.dev.backend.config;

import com.dev.backend.util.RequestUtils;
import jakarta.annotation.PostConstruct;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;

/** Nạp cấu hình app.security.trust-forwarded-headers vào RequestUtils lúc khởi động. */
@Configuration
public class RequestUtilsInitializer {

    @Value("${app.security.trust-forwarded-headers:false}")
    private boolean trustForwardedHeaders;

    @PostConstruct
    void init() {
        RequestUtils.setTrustForwardedHeaders(trustForwardedHeaders);
    }
}
