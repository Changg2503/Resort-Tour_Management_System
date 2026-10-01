package com.dev.backend.dto.response;

/**
 * UC02 — nội dung ảnh giấy tờ đã giải mã để controller trả về (không serialize ra JSON).
 */
public record HoSoGiayToFile(byte[] content, String mimeType, String fileExtension) {
}
