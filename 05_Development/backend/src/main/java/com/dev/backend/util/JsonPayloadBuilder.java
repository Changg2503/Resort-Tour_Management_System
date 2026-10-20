package com.dev.backend.util;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;

import java.math.BigDecimal;

/**
 * Dựng payload JSON cho cột {@code nhat_ky_thong_bao.payload} (kiểu JSON của MySQL).
 *
 * <p>Trước đây payload được nối chuỗi thủ công và chỉ escape {@code \} với {@code "}. Dữ liệu nghiệp vụ
 * có ký tự điều khiển — ví dụ {@code tours.itinerary} lưu lịch trình nhiều dòng, mỗi mốc giờ cách nhau
 * bằng {@code \n} — sinh ra JSON không hợp lệ và MySQL từ chối cả câu INSERT
 * ({@code Invalid JSON text: "Invalid encoding in string."}), làm vỡ luôn giao dịch đang chạy
 * (admin xác nhận booking tour trả về 500).
 *
 * <p>Vì vậy việc escape được giao cho Jackson: nó xử lý đúng ký tự điều khiển, dấu nháy, backslash
 * và Unicode. Không tự nối chuỗi JSON nữa.
 */
public final class JsonPayloadBuilder {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    private final ObjectNode node = MAPPER.createObjectNode();

    private JsonPayloadBuilder() {
    }

    public static JsonPayloadBuilder create() {
        return new JsonPayloadBuilder();
    }

    /**
     * Trường chuỗi. Giá trị null ghi thành literal {@code null} (giữ nguyên hành vi cũ của jsonOrNull).
     *
     * <p>Chỉ nhận {@code String} để {@code put(field, null)} không bị nhập nhằng overload — số dùng
     * {@link #putNumber(String, Number)}.
     */
    public JsonPayloadBuilder put(String field, String value) {
        node.put(field, value);
        return this;
    }

    /** Trường số, giữ nguyên scale của BigDecimal (6.00 không bị rút thành 6). */
    public JsonPayloadBuilder putNumber(String field, Number value) {
        if (value == null) {
            node.putNull(field);
        } else if (value instanceof BigDecimal bigDecimal) {
            node.put(field, bigDecimal);
        } else if (value instanceof Integer intValue) {
            node.put(field, intValue.intValue());
        } else if (value instanceof Long longValue) {
            node.put(field, longValue.longValue());
        } else {
            node.put(field, new BigDecimal(value.toString()));
        }
        return this;
    }

    /** Dùng cho LocalDate / LocalTime / UUID… — ghi dạng chuỗi theo {@code toString()}, null thành {@code null}. */
    public JsonPayloadBuilder putAsText(String field, Object value) {
        node.put(field, value == null ? null : value.toString());
        return this;
    }

    public String build() {
        try {
            return MAPPER.writeValueAsString(node);
        } catch (JsonProcessingException e) {
            // ObjectNode chỉ chứa node nguyên thủy nên nhánh này không xảy ra trong thực tế.
            throw new IllegalStateException("Không serialize được payload thông báo", e);
        }
    }
}
