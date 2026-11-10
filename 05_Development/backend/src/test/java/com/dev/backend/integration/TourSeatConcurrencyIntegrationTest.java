package com.dev.backend.integration;

import com.dev.backend.constant.enums.DepartureStatus;
import com.dev.backend.entity.LichKhoiHanhTour;
import com.dev.backend.entity.Tour;
import com.dev.backend.repository.LichKhoiHanhTourRepository;
import com.dev.backend.repository.TourRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * BR-BIZ-31: nhiều khách tranh chỗ cuối cùng lúc. Mỗi luồng cần transaction thật đã commit nên test này KHÔNG dùng
 * @Transactional rollback: dữ liệu tạo ra được xóa trong @AfterEach.
 */
class TourSeatConcurrencyIntegrationTest extends AbstractMysqlIntegrationTest {

    private static final int CAPACITY = 5;
    private static final int CUSTOMERS = 12;

    @Autowired
    private TourRepository tourRepository;
    @Autowired
    private LichKhoiHanhTourRepository lichKhoiHanhRepository;
    @Autowired
    private TransactionTemplate transactionTemplate;

    private Tour tour;
    private LichKhoiHanhTour lich;

    @BeforeEach
    void setUp() {
        String suffix = UUID.randomUUID().toString().substring(0, 6).toUpperCase();
        tour = tourRepository.save(Tour.builder()
                .code("CC-" + suffix).name("Tour đồng thời " + suffix)
                .durationHours(new BigDecimal("6")).pricePerPerson(new BigDecimal("100000"))
                .safetyWarning("An toàn").insuranceInfo("Bảo hiểm").build());
        lich = lichKhoiHanhRepository.save(LichKhoiHanhTour.builder()
                .tour(tour).departureDate(LocalDate.now().plusDays(5)).departureTime(LocalTime.of(8, 0))
                .capacity(CAPACITY).bookedSeats(0).build());
    }

    @AfterEach
    void cleanUp() {
        lichKhoiHanhRepository.deleteById(lich.getId());
        tourRepository.deleteById(tour.getId());
    }

    @Test
    @DisplayName("12 khách đồng thời giành 5 chỗ: đúng 5 người thắng, không bán quá, lịch chuyển FULL")
    void nhieuKhachTranhCho_khongBanQua() throws Exception {
        CountDownLatch startSignal = new CountDownLatch(1);
        List<Future<Integer>> results = new ArrayList<>();
        try (ExecutorService pool = Executors.newFixedThreadPool(CUSTOMERS)) {
            for (int index = 0; index < CUSTOMERS; index++) {
                results.add(pool.submit(() -> {
                    startSignal.await();
                    return transactionTemplate.execute(status -> lichKhoiHanhRepository.reserveSeats(lich.getId(), 1));
                }));
            }
            startSignal.countDown();

            int winners = 0;
            for (Future<Integer> result : results) {
                winners += result.get();
            }

            assertThat(winners).isEqualTo(CAPACITY);
        }

        LichKhoiHanhTour saved = lichKhoiHanhRepository.findById(lich.getId()).orElseThrow();
        assertThat(saved.getBookedSeats()).isEqualTo(CAPACITY);
        assertThat(saved.getStatus()).isEqualTo(DepartureStatus.FULL);
    }
}
