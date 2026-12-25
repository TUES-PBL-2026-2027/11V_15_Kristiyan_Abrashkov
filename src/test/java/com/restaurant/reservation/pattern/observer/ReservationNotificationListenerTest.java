package com.restaurant.reservation.pattern.observer;

import com.restaurant.reservation.entity.Reservation;
import com.restaurant.reservation.entity.ReservationNotification;
import com.restaurant.reservation.entity.ReservationStatus;
import com.restaurant.reservation.entity.RestaurantTable;
import com.restaurant.reservation.entity.User;
import com.restaurant.reservation.entity.UserRole;
import com.restaurant.reservation.repository.ReservationNotificationRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;

@ExtendWith(MockitoExtension.class)
class ReservationNotificationListenerTest {

    private static final int TABLE_CAPACITY = 4;
    private static final int GUEST_COUNT = 2;
    private static final Instant START_TIME = Instant.parse("2027-01-15T18:00:00Z");
    private static final Instant END_TIME = Instant.parse("2027-01-15T20:00:00Z");
    private static final Instant EVENT_TIME = Instant.parse("2027-01-10T12:00:00Z");

    @Mock
    private ReservationNotificationRepository notificationRepository;

    @Captor
    private ArgumentCaptor<ReservationNotification> notificationCaptor;

    private ReservationNotificationListener listener;

    @BeforeEach
    void setUp() {
        listener = new ReservationNotificationListener(notificationRepository);
    }

    @Test
    @DisplayName("Status change to CONFIRMED saves unread notification with STATUS_CHANGED_TO_CONFIRMED event type")
    void onReservationStatusChangedToConfirmedSavesUnreadNotification() {
        Reservation reservation = createReservation(ReservationStatus.CONFIRMED);
        ReservationStatusChangedEvent event = new ReservationStatusChangedEvent(
                reservation,
                ReservationStatus.PENDING,
                ReservationStatus.CONFIRMED,
                EVENT_TIME
        );

        listener.onReservationStatusChanged(event);

        assertSavedNotification(reservation, ReservationStatus.PENDING, ReservationStatus.CONFIRMED);
    }

    @Test
    @DisplayName("Status change to REJECTED saves unread notification with STATUS_CHANGED_TO_REJECTED event type")
    void onReservationStatusChangedToRejectedSavesUnreadNotification() {
        Reservation reservation = createReservation(ReservationStatus.REJECTED);
        ReservationStatusChangedEvent event = new ReservationStatusChangedEvent(
                reservation,
                ReservationStatus.PENDING,
                ReservationStatus.REJECTED,
                EVENT_TIME
        );

        listener.onReservationStatusChanged(event);

        assertSavedNotification(reservation, ReservationStatus.PENDING, ReservationStatus.REJECTED);
    }

    @Test
    @DisplayName("Status change to CANCELLED saves unread notification with STATUS_CHANGED_TO_CANCELLED event type")
    void onReservationStatusChangedToCancelledSavesUnreadNotification() {
        Reservation reservation = createReservation(ReservationStatus.CANCELLED);
        ReservationStatusChangedEvent event = new ReservationStatusChangedEvent(
                reservation,
                ReservationStatus.CONFIRMED,
                ReservationStatus.CANCELLED,
                EVENT_TIME
        );

        listener.onReservationStatusChanged(event);

        assertSavedNotification(reservation, ReservationStatus.CONFIRMED, ReservationStatus.CANCELLED);
    }

    @Test
    @DisplayName("Null status-changed event throws NullPointerException without interacting with repository")
    void onReservationStatusChangedWithNullEventThrowsNullPointerException() {
        assertThrows(NullPointerException.class, () -> listener.onReservationStatusChanged(null));
        verifyNoInteractions(notificationRepository);
    }

    private void assertSavedNotification(Reservation expectedReservation,
                                         ReservationStatus previousStatus,
                                         ReservationStatus newStatus) {
        verify(notificationRepository).save(notificationCaptor.capture());
        verifyNoMoreInteractions(notificationRepository);

        ReservationNotification savedNotification = notificationCaptor.getValue();
        assertNotNull(savedNotification);
        assertSame(expectedReservation, savedNotification.getReservation());
        assertEquals("STATUS_CHANGED_TO_" + newStatus.name(), savedNotification.getEventType());
        assertFalse(savedNotification.isRead());
        assertNotNull(savedNotification.getMessage());
        assertFalse(savedNotification.getMessage().isBlank());
        assertTrue(savedNotification.getMessage().contains(previousStatus.name()));
        assertTrue(savedNotification.getMessage().contains(newStatus.name()));
    }

    private Reservation createReservation(ReservationStatus status) {
        User client = new User("client@example.com", "hashed-password", "John Doe", UserRole.CLIENT);
        RestaurantTable table = new RestaurantTable("T1", TABLE_CAPACITY);
        Reservation reservation = new Reservation(
                client,
                table,
                START_TIME,
                END_TIME,
                GUEST_COUNT,
                null
        );
        reservation.changeStatus(status);
        return reservation;
    }
}
