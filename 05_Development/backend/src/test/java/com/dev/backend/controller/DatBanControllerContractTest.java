package com.dev.backend.controller;

import com.dev.backend.dto.request.DatBanChangeTableRequest;
import com.dev.backend.dto.request.DatBanStatusRequest;
import org.junit.jupiter.api.Test;
import org.springframework.security.access.prepost.PreAuthorize;

import java.util.Arrays;

import static org.assertj.core.api.Assertions.assertThat;

class DatBanControllerContractTest {

    @Test
    void managementEndpoints_requireStaffRole() throws Exception {
        PreAuthorize staffListRule = DatBanController.class
                .getDeclaredMethod(
                        "getStaffReservations",
                        java.time.LocalDate.class,
                        java.time.LocalDate.class,
                        java.time.LocalDate.class,
                        com.dev.backend.constant.enums.TableReservationStatus.class,
                        String.class,
                        int.class,
                        int.class)
                .getAnnotation(PreAuthorize.class);
        PreAuthorize statusRule = DatBanController.class
                .getDeclaredMethod("updateReservationStatus", String.class, DatBanStatusRequest.class)
                .getAnnotation(PreAuthorize.class);
        PreAuthorize changeTableRule = DatBanController.class
                .getDeclaredMethod("changeTable", String.class, DatBanChangeTableRequest.class)
                .getAnnotation(PreAuthorize.class);

        assertThat(staffListRule.value()).contains("FNB_STAFF", "MANAGER", "ADMIN");
        assertThat(statusRule.value()).contains("FNB_STAFF", "MANAGER", "ADMIN");
        assertThat(changeTableRule.value()).contains("FNB_STAFF", "MANAGER", "ADMIN");
    }

    @Test
    void guestCancellationAndPendingConfirmationEndpoints_areRemoved() {
        assertThat(Arrays.stream(DatBanController.class.getDeclaredMethods())
                .map(java.lang.reflect.Method::getName))
                .doesNotContain("cancelReservation", "getPendingReservations", "confirmReservation");
    }
}
