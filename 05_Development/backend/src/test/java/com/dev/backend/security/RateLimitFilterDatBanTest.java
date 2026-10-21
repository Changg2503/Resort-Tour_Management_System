package com.dev.backend.security;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class RateLimitFilterDatBanTest {

    @Test
    void publicTableReservationPost_isRateLimited() {
        assertThat(RateLimitFilter.isPublicBookingWrite("POST", "/api/dat-ban")).isTrue();
        assertThat(RateLimitFilter.isPublicBookingWrite("GET", "/api/dat-ban")).isFalse();
        assertThat(RateLimitFilter.isPublicBookingWrite("PATCH", "/api/dat-ban/id/status")).isFalse();
    }
}
