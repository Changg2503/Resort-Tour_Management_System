package com.dev.backend.security;

import com.dev.backend.util.RequestUtils;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.lang.NonNull;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.util.UrlPathHelper;

import java.io.IOException;
import java.net.Inet6Address;
import java.net.InetAddress;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Pattern;

/**
 * BR-TECH-01: giới hạn tối đa N request/phút/IP (mặc định 100) trên các endpoint xác thực
 * (tính chung cho mọi endpoint auth của cùng 1 IP) -> 429 + Retry-After.
 * <ul>
 *   <li>Thuật toán "sliding window counter": ước lượng = prev * (phần còn lại của cửa sổ trước) + curr.</li>
 *   <li>W1-M1: so khớp trên path ĐÃ GIẢI MÃ + CHUẨN HÓA (bỏ ;jsessionid, //, ./, ../, "/" cuối, chữ thường)
 *       và giới hạn MỌI path dưới /api/auth/ (trừ /logout) -> không né được bằng /api/auth/%6Cogin.</li>
 *   <li>W1-m5: map có trần cứng; IPv6 gộp theo /64; khi đầy, IP mới dùng chung 1 bộ đếm "tràn";
 *       dọn định kỳ bằng job (không quét map trong đường xử lý request).</li>
 * </ul>
 * IP lấy qua RequestUtils (chỉ tin X-Forwarded-For khi app.security.trust-forwarded-headers=true).
 */
@Component
@Slf4j
public class RateLimitFilter extends OncePerRequestFilter {

    static final String BODY = "{\"code\":429,\"msg\":\"Quá nhiều yêu cầu, vui lòng thử lại sau\"}";
    private static final long WINDOW_MS = 60_000L;
    static final String AUTH_PREFIX = "/api/auth/";
    /** Đăng xuất không cần giới hạn (luôn cho phép thu hồi phiên). */
    static final String LOGOUT_PATH = "/api/auth/logout";
    /** Bộ đếm dùng chung cho các IP mới khi map đã đầy. */
    static final String OVERFLOW_KEY = "__overflow__";
    private static final Pattern IPV6_LITERAL = Pattern.compile("[0-9a-fA-F:.%]+");

    private final int limit;
    private final int maxTrackedIps;
    private final Map<String, Window> windows = new ConcurrentHashMap<>();
    private final UrlPathHelper pathHelper = new UrlPathHelper();
    private Clock clock = Clock.systemUTC();
    private volatile long lastOverflowWarn;

    @Autowired
    public RateLimitFilter(@Value("${app.security.rate-limit.auth-requests-per-minute:100}") int limit) {
        this(limit, 100_000);
    }

    /** maxTrackedIps tùy chỉnh — dùng trong unit test. */
    public RateLimitFilter(int limit, int maxTrackedIps) {
        this.limit = limit;
        this.maxTrackedIps = maxTrackedIps;
        pathHelper.setUrlDecode(true);
        pathHelper.setRemoveSemicolonContent(true);
    }

    /** Chỉ dùng trong unit test. */
    public void setClock(Clock clock) {
        this.clock = clock;
    }

    @Override
    protected boolean shouldNotFilter(@NonNull HttpServletRequest request) {
        if ("OPTIONS".equalsIgnoreCase(request.getMethod())) return true;   // CORS preflight không tính
        String path = normalizePath(request);
        return !isLimitedPath(path) && !isPublicBookingWrite(request.getMethod(), path);
    }

    static boolean isLimitedPath(String path) {
        return path.startsWith(AUTH_PREFIX) && !path.equals(LOGOUT_PATH);
    }

    /**
     * PAY-12: endpoint public mở cho khách không có tài khoản — tạo đơn, bấm "Tôi đã chuyển khoản"
     * (gọi SePay API), tra cứu đơn. GET trạng thái thanh toán KHÔNG giới hạn vì FE poll mỗi 3 giây.
     */
    static boolean isPublicBookingWrite(String method, String path) {
        if (!"POST".equalsIgnoreCase(method)) return false;
        return path.equals("/api/dat-phong") || path.equals("/api/dat-tour") || path.equals("/api/dat-ban")
                || path.equals("/api/tra-cuu-don")
                || (path.startsWith("/api/thanh-toan/") && (path.endsWith("/kiem-tra") || path.endsWith("/huy")));
    }

    @Override
    protected void doFilterInternal(@NonNull HttpServletRequest request,
                                    @NonNull HttpServletResponse response,
                                    @NonNull FilterChain filterChain) throws ServletException, IOException {
        String ip = RequestUtils.clientIp(request);
        long retryAfter = tryAcquire(clientKey(ip));
        if (retryAfter > 0) {
            log.debug("Rate limit: IP {} vượt {} req/phút trên endpoint xác thực", ip, limit);
            response.setStatus(HttpStatus.TOO_MANY_REQUESTS.value());
            response.setHeader(HttpHeaders.RETRY_AFTER, String.valueOf(retryAfter));
            response.setContentType(MediaType.APPLICATION_JSON_VALUE);
            response.setCharacterEncoding(StandardCharsets.UTF_8.name());
            response.getWriter().write(BODY);
            return;
        }
        filterChain.doFilter(request, response);
    }

    /**
     * Ghi nhận 1 request của khóa (IP / prefix IPv6).
     * @return 0 nếu được phép; > 0 = số giây client nên chờ (giá trị Retry-After)
     */
    public long tryAcquire(String key) {
        long now = clock.millis();
        // W1-m5: trần cứng — không thêm khóa mới khi đầy, dồn vào bộ đếm tràn (không quét map ở đây)
        if (windows.size() >= maxTrackedIps && !windows.containsKey(key)) {
            if (now - lastOverflowWarn > WINDOW_MS) {
                lastOverflowWarn = now;
                log.warn("RateLimitFilter: vượt {} IP đang theo dõi — IP mới dùng chung bộ đếm tràn", maxTrackedIps);
            }
            key = OVERFLOW_KEY;
        }
        long[] retry = {0};
        windows.compute(key, (k, w) -> {
            Window win = (w == null) ? new Window(now / WINDOW_MS) : w;
            win.roll(now / WINDOW_MS);
            double elapsed = (now % WINDOW_MS) / (double) WINDOW_MS;
            double estimate = win.prev * (1 - elapsed) + win.curr;
            if (estimate + 1 > limit) {
                retry[0] = retryAfterSeconds(win, now);
            } else {
                win.curr++;
            }
            return win;
        });
        return retry[0];
    }

    /** Số giây tới khi ước lượng đủ nhỏ để nhận thêm 1 request (tối thiểu 1s, tối đa 60s). */
    private long retryAfterSeconds(Window win, long now) {
        long windowEnd = (win.index + 1) * WINDOW_MS;
        long ms;
        if (win.curr + 1 > limit) {
            ms = windowEnd - now;   // riêng cửa sổ hiện tại đã đầy -> chờ sang cửa sổ mới
        } else if (win.prev > 0) {
            // cần prev * (1 - t) + curr <= limit - 1  ->  t >= 1 - (limit - 1 - curr) / prev
            double needed = 1 - (limit - 1 - win.curr) / (double) win.prev;
            ms = (long) (needed * WINDOW_MS) - (now % WINDOW_MS);
        } else {
            ms = windowEnd - now;
        }
        return Math.max(1, Math.min(60, (long) Math.ceil(ms / 1000.0)));
    }

    /** Job dọn khóa không có request trong 2 cửa sổ gần nhất (mỗi 30 giây). */
    @Scheduled(fixedDelay = 30_000)
    public void purgeStale() {
        long current = clock.millis() / WINDOW_MS;
        windows.entrySet().removeIf(e -> e.getValue().index < current - 1);
    }

    public int trackedIps() {
        return windows.size();
    }

    /** IPv4 giữ nguyên; IPv6 gộp theo prefix /64 (1 thuê bao thường có cả dải /64). */
    static String clientKey(String ip) {
        if (ip == null || ip.isBlank()) return "unknown";
        if (ip.indexOf(':') < 0 || !IPV6_LITERAL.matcher(ip).matches()) return ip;
        try {
            // Chuỗi chứa ':' và chỉ gồm hex -> InetAddress phân tích literal, KHÔNG tra DNS
            InetAddress addr = InetAddress.getByName(ip);
            if (addr instanceof Inet6Address) {
                byte[] b = addr.getAddress();
                StringBuilder sb = new StringBuilder("v6:");
                for (int i = 0; i < 8; i += 2) {
                    sb.append(String.format("%02x%02x", b[i], b[i + 1]));
                    if (i < 6) sb.append(':');
                }
                return sb.append("::/64").toString();
            }
            return addr.getHostAddress();
        } catch (Exception e) {
            return ip;
        }
    }

    /**
     * W1-M1: path trong ứng dụng đã giải mã %XX, bỏ ";..." , gộp "//", xử lý "." / "..", bỏ "/" cuối, chữ thường.
     */
    String normalizePath(HttpServletRequest request) {
        String path;
        try {
            path = pathHelper.getPathWithinApplication(request);
        } catch (RuntimeException e) {
            path = request.getRequestURI();
        }
        if (path == null) return "";
        path = path.replace('\\', '/').replaceAll("/{2,}", "/");
        path = StringUtils.cleanPath(path);
        if (path.length() > 1 && path.endsWith("/")) path = path.substring(0, path.length() - 1);
        return path.toLowerCase(Locale.ROOT);
    }

    /** Bộ đếm của 1 khóa; chỉ được sửa bên trong ConcurrentHashMap.compute (đã khóa theo key). */
    private static final class Window {
        long index;
        int curr;
        int prev;

        Window(long index) {
            this.index = index;
        }

        void roll(long nowIndex) {
            if (nowIndex == index) return;
            prev = (nowIndex == index + 1) ? curr : 0;
            curr = 0;
            index = nowIndex;
        }
    }
}
