package com.dev.backend.config;

import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

/**
 * Review m1 (Phase 0 M3): profile mặc định là dev (khóa JWT/AES công khai trong git).
 * Cảnh báo rõ ràng khi khởi động để không vô tình chạy production bằng khóa dev.
 * Production phải đặt SPRING_PROFILES_ACTIVE=prod — application-prod.yml không có giá trị mặc định.
 */
@Component
@Profile("dev")
@Slf4j
public class DevProfileGuard implements ApplicationRunner {

    @Override
    public void run(ApplicationArguments args) {
        log.warn("==========================================================================");
        log.warn(" ĐANG CHẠY PROFILE 'dev' — khóa JWT/AES là khóa công khai trong git.");
        log.warn(" KHÔNG dùng cho production: đặt SPRING_PROFILES_ACTIVE=prod và các biến môi trường bí mật.");
        log.warn("==========================================================================");
    }
}
