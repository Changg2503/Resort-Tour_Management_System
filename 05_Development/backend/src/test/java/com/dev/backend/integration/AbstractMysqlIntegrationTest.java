package com.dev.backend.integration;

import com.dev.backend.BackendApplication;
import io.github.cdimascio.dotenv.Dotenv;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

/**
 * Nền chung cho integration test trên MySQL local thật (SQL của module tour / folio là native MySQL,
 * có trigger và cột sinh nên không chạy được trên DB nhúng).
 * Ép cấu hình để test không chạm dịch vụ thật: email chỉ ghi log, không gọi SePay API, khóa webhook giả,
 * tắt các job cron (đặc biệt job dọn dữ liệu cá nhân) để không ảnh hưởng dữ liệu dev.
 */
@SpringBootTest(
        classes = BackendApplication.class,
        webEnvironment = SpringBootTest.WebEnvironment.MOCK,
        properties = {
                "spring.task.scheduling.enabled=false",
                "app.mail.mode=log",
                "app.payment.mock-success=false",
                "app.payment.sepay.api-token=",
                "app.payment.sepay.webhook-api-key=" + AbstractMysqlIntegrationTest.WEBHOOK_KEY,
                "app.data-retention.job-cron=-",
                "app.privacy.purge-job-cron=-",
                "app.tour-scheduler.departure-cron=-",
                "app.tour-scheduler.attendance-close-cron=-",
        })
public abstract class AbstractMysqlIntegrationTest {

    protected static final String WEBHOOK_KEY = "integration-test-webhook-key";

    @DynamicPropertySource
    static void databaseProperties(DynamicPropertyRegistry registry) {
        Dotenv dotenv = Dotenv.configure().ignoreIfMissing().load();
        String username = dotenv.get("DB_USERNAME");
        String password = dotenv.get("DB_PASSWORD");
        if (username != null) {
            registry.add("spring.datasource.username", () -> username);
        }
        if (password != null) {
            registry.add("spring.datasource.password", () -> password);
        }
    }
}
