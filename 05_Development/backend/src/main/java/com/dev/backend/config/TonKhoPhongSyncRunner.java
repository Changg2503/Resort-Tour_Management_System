package com.dev.backend.config;

import com.dev.backend.repository.TonKhoPhongRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;

/**
 * [BR-BIZ-21] Tồn kho seed sẵn ~90 ngày với allotment = số phòng lúc seed. Trước khi có đồng bộ trong
 * PhongServiceImpl, đổi phòng sang hỏng / ngừng hoạt động không làm giảm allotment -> khách đặt được quá số
 * phòng thật. Chạy 1 lần khi khởi động để kéo allotment các đêm sắp tới về đúng số phòng IN_SERVICE.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class TonKhoPhongSyncRunner implements ApplicationRunner {

    private final TonKhoPhongRepository tonKhoPhongRepository;

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        int updated = tonKhoPhongRepository.dongBoAllotmentTatCa(LocalDate.now());
        log.info("Đồng bộ tồn kho phòng theo số phòng đang hoạt động: {} dòng", updated);
    }
}
