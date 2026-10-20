package com.dev.backend.util;

/**
 * Tiện ích dựng điều kiện tìm kiếm cho Specification.
 */
public final class QueryUtils {

    private QueryUtils() {
    }

    /**
     * Escape ký tự đặc biệt của LIKE (\, %, _) -> người dùng gõ "%" không khớp mọi bản ghi.
     * Dùng kèm {@code cb.like(expression, pattern, '\\')}.
     */
    public static String escapeLike(String value) {
        return value.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }
}
