package com.restaurant.reservation.dto;

import com.restaurant.reservation.entity.ReservationNotification;

import java.time.Instant;
import java.util.Objects;

public record NotificationResponse(
        Long id,
        Long reservationId,
        String eventType,
        String message,
        boolean read,
        Instant createdAt
) {
    public static NotificationResponse from(ReservationNotification notification) {
        Objects.requireNonNull(notification, "notification must not be null");
        return new NotificationResponse(
                notification.getId(),
                notification.getReservation().getId(),
                notification.getEventType(),
                notification.getMessage(),
                notification.isRead(),
                notification.getCreatedAt()
        );
    }
}
