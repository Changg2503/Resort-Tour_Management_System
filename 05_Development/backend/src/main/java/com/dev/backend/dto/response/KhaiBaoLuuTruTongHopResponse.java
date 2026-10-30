package com.dev.backend.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class KhaiBaoLuuTruTongHopResponse {
    private LocalDate ngay;
    /** Khách đến (khai báo) trong ngày. */
    private long tongKhach;
    private long daKhaiBao;
    private long chuaKhaiBao;
    private long quaHan;
    /** Khách quá hạn chưa gửi ở mọi ngày (tồn đọng). */
    private long quaHanTatCa;
    /** Hạn gần nhất của khách chưa gửi, chưa quá hạn (null nếu không còn). */
    private LocalDateTime hanGanNhat;
}
