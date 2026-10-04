package com.dev.backend.config;

import com.dev.backend.security.MustChangePasswordInterceptor;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
@RequiredArgsConstructor
public class WebMvcConfig implements WebMvcConfigurer {

    private final MustChangePasswordInterceptor mustChangePasswordInterceptor;

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        // UC03: chặn mọi API khi còn mật khẩu tạm (ngoại lệ xử lý trong interceptor)
        registry.addInterceptor(mustChangePasswordInterceptor).addPathPatterns("/api/**");
    }
}
