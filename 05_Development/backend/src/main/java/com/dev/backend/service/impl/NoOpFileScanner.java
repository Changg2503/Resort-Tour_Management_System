package com.dev.backend.service.impl;

import com.dev.backend.service.FileScanner;
import org.springframework.stereotype.Component;

/**
 * Trình quét mặc định (UC02 bước 6): không quét, luôn coi là sạch (dev/demo chưa có antivirus).
 * Khi tích hợp antivirus thật: tạo bean FileScanner khác đánh dấu @Primary.
 */
@Component
public class NoOpFileScanner implements FileScanner {

    @Override
    public ScanResult scan(byte[] content, String detectedMimeType) {
        return ScanResult.ok();
    }
}
