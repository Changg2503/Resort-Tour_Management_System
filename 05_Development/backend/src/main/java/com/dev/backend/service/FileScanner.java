package com.dev.backend.service;

/**
 * UC02 bước 6: điểm móc quét virus/mã độc cho file giấy tờ trước khi lưu.
 * Mặc định dùng NoOpFileScanner; production có thể thay bằng bean tích hợp ClamAV (clamd INSTREAM)...
 */
public interface FileScanner {

    ScanResult scan(byte[] content, String detectedMimeType);

    record ScanResult(boolean clean, String reason) {
        public static ScanResult ok() {
            return new ScanResult(true, null);
        }

        public static ScanResult infected(String reason) {
            return new ScanResult(false, reason);
        }
    }
}
