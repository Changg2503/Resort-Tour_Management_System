package com.dev.backend.repository;

import com.dev.backend.BackendApplication;
import com.dev.backend.constant.enums.TableReservationStatus;
import com.dev.backend.entity.BanAn;
import com.dev.backend.entity.DatBan;
import io.github.cdimascio.dotenv.Dotenv;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(
        classes = BackendApplication.class,
        webEnvironment = SpringBootTest.WebEnvironment.NONE,
        properties = "spring.task.scheduling.enabled=false")
@Transactional
class DatBanRepositoryIntegrationTest {

    private static final LocalDate OCTOBER_16 = LocalDate.of(2026, 10, 16);
    private static final LocalDate OCTOBER_17 = LocalDate.of(2026, 10, 17);
    private static final List<TableReservationStatus> OCCUPYING_STATUSES = List.of(
            TableReservationStatus.CONFIRMED,
            TableReservationStatus.SEATED);

    @Autowired
    private DatBanRepository datBanRepository;
    @Autowired
    private BanAnRepository banAnRepository;

    private BanAn table;

    @DynamicPropertySource
    static void databaseProperties(DynamicPropertyRegistry registry) {
        Dotenv dotenv = Dotenv.configure().ignoreIfMissing().load();
        String username = dotenv.get("DB_USERNAME");
        String password = dotenv.get("DB_PASSWORD");
        if (username != null) {
            registry.add("spring.datasource.username", () -> username);
        }
        if (password != null) {
            registry.add("spring.datasource.password", () -> password);
        }
    }

    @BeforeEach
    void setUp() {
        table = banAnRepository.saveAndFlush(BanAn.builder()
                .tableNumber("OV" + UUID.randomUUID().toString().substring(0, 8))
                .capacity(4)
                .zone("Overlap Test")
                .isActive(true)
                .build());
    }

    @Test
    void sameDateEarlyReservation_doesNotOverlapLateReservationCrossingMidnight() {
        saveReservation(TableReservationStatus.CONFIRMED,
                OCTOBER_16, LocalTime.of(23, 35), LocalTime.of(1, 35));

        assertThat(findOccupied(OCTOBER_16, LocalTime.of(0, 35), LocalTime.of(2, 35)))
                .doesNotContain(table.getId());
    }

    @Test
    void nextDateEarlyReservation_overlapsPreviousReservationCrossingMidnight() {
        saveReservation(TableReservationStatus.CONFIRMED,
                OCTOBER_16, LocalTime.of(23, 35), LocalTime.of(1, 35));

        assertThat(findOccupied(OCTOBER_17, LocalTime.of(0, 35), LocalTime.of(2, 35)))
                .contains(table.getId());
    }

    @Test
    void adjacentReservationsAtMidnightBoundary_doNotOverlap() {
        saveReservation(TableReservationStatus.CONFIRMED,
                OCTOBER_16, LocalTime.of(22, 30), LocalTime.of(0, 30));

        assertThat(findOccupied(OCTOBER_17, LocalTime.of(0, 30), LocalTime.of(2, 30)))
                .doesNotContain(table.getId());
    }

    @Test
    void overlappingReservationsOnSameDate_areDetected() {
        saveReservation(TableReservationStatus.SEATED,
                OCTOBER_16, LocalTime.of(18, 0), LocalTime.of(20, 0));

        assertThat(findOccupied(OCTOBER_16, LocalTime.of(19, 0), LocalTime.of(21, 0)))
                .contains(table.getId());
    }

    @Test
    void sameClockTimesOnDifferentDates_doNotOverlap() {
        saveReservation(TableReservationStatus.CONFIRMED,
                OCTOBER_16, LocalTime.of(18, 0), LocalTime.of(20, 0));

        assertThat(findOccupied(OCTOBER_17, LocalTime.of(18, 0), LocalTime.of(20, 0)))
                .doesNotContain(table.getId());
    }

    @Test
    void finishedReservations_doNotOccupyTable() {
        saveReservation(TableReservationStatus.CANCELLED,
                OCTOBER_16, LocalTime.of(18, 0), LocalTime.of(20, 0));
        saveReservation(TableReservationStatus.NO_SHOW,
                OCTOBER_16, LocalTime.of(18, 0), LocalTime.of(20, 0));
        saveReservation(TableReservationStatus.COMPLETED,
                OCTOBER_16, LocalTime.of(20, 0), LocalTime.of(22, 0));

        assertThat(findOccupied(OCTOBER_16, LocalTime.of(18, 30), LocalTime.of(21, 30)))
                .doesNotContain(table.getId());
    }

    private List<String> findOccupied(LocalDate date, LocalTime start, LocalTime end) {
        return datBanRepository.findOccupiedTableIds(date, start, end, OCCUPYING_STATUSES);
    }

    private DatBan saveReservation(
            TableReservationStatus status,
            LocalDate date,
            LocalTime start,
            LocalTime end) {
        return datBanRepository.saveAndFlush(DatBan.builder()
                .banAn(table)
                .preferredZone(table.getZone())
                .reservationDate(date)
                .slotStart(start)
                .slotEnd(end)
                .partySize(2)
                .contactName("Khách kiểm thử overlap")
                .contactPhone("0900000012")
                .contactEmail("overlap@example.test")
                .status(status)
                .note("Module 3 overlap integration test")
                .build());
    }
}
