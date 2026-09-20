package com.dev.backend.dto.response;

import java.time.LocalDate;

public interface ManifestProjection {
    String getBookingCode();
    String getContactName();
    String getContactPhone();
    Integer getNumParticipants();
    String getStatus();
    LocalDate getDepartureDate();
}
