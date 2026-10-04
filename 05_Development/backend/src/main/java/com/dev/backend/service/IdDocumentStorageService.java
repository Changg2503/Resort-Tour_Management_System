package com.dev.backend.service;

/**
 * BR-LEGAL-01: kho lưu file giấy tờ định danh ĐÃ MÃ HÓA (không phục vụ public, không có URL trực tiếp).
 * Khóa (key) có dạng "<uuid>.enc"; mọi khóa khác bị từ chối (chống path traversal).
 */
public interface IdDocumentStorageService {

    /** Ghi dữ liệu đã mã hóa, trả về key để lưu vào ho_so_khach.id_document_image_url. */
    String store(byte[] encrypted);

    /** Đọc dữ liệu đã mã hóa; ném CommonException 404 nếu không tồn tại. */
    byte[] read(String key);

    /** Xóa file (không lỗi nếu không tồn tại hoặc key null). Dùng cả cho UC05 (xóa/ẩn danh dữ liệu). */
    void delete(String key);

    /** true nếu key hợp lệ và file tồn tại. */
    boolean exists(String key);
}
