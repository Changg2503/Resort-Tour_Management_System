package com.dev.backend.security;

import com.dev.backend.security.crypto.CryptoService;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.util.Date;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * BR-BIZ-03: danh sách access token đã logout (in-memory, sống tới khi token hết hạn — tối đa 15 phút).
 * Lưu SHA-256 của token thay cho token gốc; có job dọn định kỳ để không phình bộ nhớ.
 */
@Service
public class TokenBlacklistService {

    // key = SHA-256(token), value = thời điểm token hết hạn (sau đó không cần giữ nữa)
    private final Map<String, Date> blacklist = new ConcurrentHashMap<>();

    public void add(String token, Date expiration) {
        if (token == null || expiration == null) return;
        blacklist.put(CryptoService.sha256Hex(token), expiration);
    }

    public boolean isBlacklisted(String token) {
        if (token == null) return false;
        String key = CryptoService.sha256Hex(token);
        Date exp = blacklist.get(key);
        if (exp == null) return false;
        if (exp.before(new Date())) {   // token đã hết hạn -> dọn luôn
            blacklist.remove(key);
            return false;
        }
        return true;
    }

    /** Dọn các token đã hết hạn mỗi 5 phút. */
    @Scheduled(fixedDelay = 300_000)
    public void purgeExpired() {
        Date now = new Date();
        blacklist.entrySet().removeIf(e -> e.getValue().before(now));
    }

    int size() {
        return blacklist.size();
    }
}
