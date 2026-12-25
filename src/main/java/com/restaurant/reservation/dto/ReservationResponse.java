package com.restaurant.reservation.dto;

import com.restaurant.reservation.entity.Reservation;
import com.restaurant.reservation.entity.ReservationStatus;

import java.time.Instant;
import java.util.Objects;

public record ReservationResponse(
        Long id,
        Long userId,
        String userFullName,
        Long tableId,
        String tableName,
        Instant startTime,
        Instant endTime,
        Integer guestCount,
        String comment,
        ReservationStatus status,
        Instant createdAt,
        Instant updatedAt
) {
    public static ReservationResponse from(Reservation reservation) {
        Objects.requireNonNull(reservation, "reservation must not be null");
        return new ReservationResponse(
                reservation.getId(),
                reservation.getUser().getId(),
                reservation.getUser().getFullName(),
                reservation.getTable().getId(),
                reservation.getTable().getTableName(),
                reservation.getStartTime(),
                reservation.getEndTime(),
                reservation.getGuestCount(),
                reservation.getComment(),
                reservation.getStatus(),
                reservation.getCreatedAt(),
                reservation.getUpdatedAt()
        );
    }
}
