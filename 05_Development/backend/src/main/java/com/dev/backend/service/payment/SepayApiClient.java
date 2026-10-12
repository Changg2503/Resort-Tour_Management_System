package com.dev.backend.service.payment;

import com.dev.backend.config.SepayProperties;
import com.dev.backend.dto.response.SepayTransactionListResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.time.Duration;
import java.util.List;

/**
 * Gọi SePay API để tự kiểm tra giao dịch (cách "pull") — dùng khi chạy localhost, SePay không gọi webhook về được.
 * API có giới hạn tần suất nên chỉ gọi khi khách bấm "Tôi đã chuyển khoản".
 */
@Slf4j
@Component
public class SepayApiClient {

    private static final int RECENT_TRANSACTION_LIMIT = 50;

    private final SepayProperties props;
    private final RestClient restClient;

    public SepayApiClient(SepayProperties props) {
        this.props = props;
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofSeconds(5));
        factory.setReadTimeout(Duration.ofSeconds(10));
        this.restClient = RestClient.builder()
                .baseUrl(props.getApiBaseUrl())
                .requestFactory(factory)
                .build();
    }

    /**
     * Cache ngắn: FE tự kiểm tra định kỳ (mỗi ~15s / tab) — nhiều tab / nhiều khách cùng lúc vẫn chỉ gọi SePay
     * tối đa 1 lần mỗi CACHE_TTL_MS, tránh vượt giới hạn tần suất của SePay API.
     */
    private static final long CACHE_TTL_MS = 5_000;
    private volatile List<SepayTransactionListResponse.Transaction> cached = List.of();
    private volatile long cachedAt;

    /** Các giao dịch gần nhất của tài khoản nhận tiền; lỗi mạng / chưa cấu hình trả danh sách rỗng. */
    public synchronized List<SepayTransactionListResponse.Transaction> layGiaoDichGanDay() {
        if (System.currentTimeMillis() - cachedAt < CACHE_TTL_MS) {
            return cached;
        }
        cached = goiSepay();
        cachedAt = System.currentTimeMillis();
        return cached;
    }

    private List<SepayTransactionListResponse.Transaction> goiSepay() {
        if (!props.isApiConfigured()) {
            log.warn("Chưa cấu hình SEPAY_API_TOKEN / SEPAY_ACCOUNT_NUMBER — bỏ qua kiểm tra qua SePay API");
            return List.of();
        }
        try {
            SepayTransactionListResponse res = restClient.get()
                    .uri(u -> u.path("/userapi/transactions/list")
                            .queryParam("account_number", props.getAccountNumber())
                            .queryParam("limit", RECENT_TRANSACTION_LIMIT)
                            .build())
                    .header("Authorization", "Bearer " + props.getApiToken())
                    .retrieve()
                    .body(SepayTransactionListResponse.class);
            return res != null && res.transactions() != null ? res.transactions() : List.of();
        } catch (RestClientException e) {
            log.warn("Gọi SePay API thất bại: {}", e.getMessage());
            return List.of();
        }
    }
}
