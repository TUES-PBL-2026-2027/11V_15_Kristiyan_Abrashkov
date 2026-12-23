package com.restaurant.reservation.pattern.observer;

import com.restaurant.reservation.entity.ReservationNotification;
import com.restaurant.reservation.repository.ReservationNotificationRepository;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

import java.util.Objects;

@Component
public class ReservationNotificationListener {

    private static final String EVENT_TYPE_PREFIX = "STATUS_CHANGED_TO_";

    private final ReservationNotificationRepository notificationRepository;

    public ReservationNotificationListener(ReservationNotificationRepository notificationRepository) {
        this.notificationRepository = Objects.requireNonNull(
                notificationRepository, "notificationRepository must not be null");
    }

    @EventListener
    public void onReservationStatusChanged(ReservationStatusChangedEvent event) {
        Objects.requireNonNull(event, "event must not be null");

        String eventType = EVENT_TYPE_PREFIX + event.newStatus().name();
        String message = buildNotificationMessage(event);

        ReservationNotification notification = new ReservationNotification(
                event.reservation(),
                eventType,
                message
        );
        notificationRepository.save(notification);
    }

    private String buildNotificationMessage(ReservationStatusChangedEvent event) {
        Long reservationId = event.reservation().getId();
        String reservationReference = reservationId != null
                ? "Reservation #" + reservationId
                : "Reservation";
        return String.format(
                "%s status changed from %s to %s.",
                reservationReference,
                event.previousStatus().name(),
                event.newStatus().name()
        );
    }
}
