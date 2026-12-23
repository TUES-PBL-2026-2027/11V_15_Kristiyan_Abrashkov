package com.restaurant.reservation.pattern.observer;

import com.restaurant.reservation.entity.Reservation;
import com.restaurant.reservation.entity.ReservationStatus;

import java.time.Instant;
import java.util.Objects;

public record ReservationStatusChangedEvent(
        Reservation reservation,
        ReservationStatus previousStatus,
        ReservationStatus newStatus,
        Instant occurredAt
) {

    public ReservationStatusChangedEvent {
        Objects.requireNonNull(reservation, "reservation must not be null");
        Objects.requireNonNull(previousStatus, "previousStatus must not be null");
        Objects.requireNonNull(newStatus, "newStatus must not be null");
        Objects.requireNonNull(occurredAt, "occurredAt must not be null");
    }
}
