package com.restaurant.reservation.pattern.state;

import com.restaurant.reservation.entity.Reservation;
import com.restaurant.reservation.entity.ReservationStatus;
import com.restaurant.reservation.entity.RestaurantTable;
import com.restaurant.reservation.entity.User;
import com.restaurant.reservation.entity.UserRole;
import com.restaurant.reservation.exception.InvalidReservationStateTransitionException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;
import java.util.function.BiConsumer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ReservationStateTransitionTest {

    private static final int TABLE_CAPACITY = 4;
    private static final int GUEST_COUNT = 2;
    private static final Instant START_TIME = Instant.parse("2027-01-15T18:00:00Z");
    private static final Instant END_TIME = Instant.parse("2027-01-15T20:00:00Z");

    private ReservationStateRegistry stateRegistry;

    @BeforeEach
    void setUp() {
        stateRegistry = new ReservationStateRegistry(List.of(
                new PendingReservationState(),
                new ConfirmedReservationState(),
                new RejectedReservationState(),
                new CancelledReservationState()
        ));
    }

    @Test
    @DisplayName("PENDING -> CONFIRMED transition succeeds and updates reservation status")
    void confirmFromPendingTransitionsToConfirmed() {
        Reservation reservation = createReservationWithStatus(ReservationStatus.PENDING);

        stateRegistry.getState(reservation.getStatus()).confirm(reservation);

        assertEquals(ReservationStatus.CONFIRMED, reservation.getStatus());
    }

    @Test
    @DisplayName("PENDING -> REJECTED transition succeeds and updates reservation status")
    void rejectFromPendingTransitionsToRejected() {
        Reservation reservation = createReservationWithStatus(ReservationStatus.PENDING);

        stateRegistry.getState(reservation.getStatus()).reject(reservation);

        assertEquals(ReservationStatus.REJECTED, reservation.getStatus());
    }

    @Test
    @DisplayName("PENDING -> CANCELLED transition succeeds and updates reservation status")
    void cancelFromPendingTransitionsToCancelled() {
        Reservation reservation = createReservationWithStatus(ReservationStatus.PENDING);

        stateRegistry.getState(reservation.getStatus()).cancel(reservation);

        assertEquals(ReservationStatus.CANCELLED, reservation.getStatus());
    }

    @Test
    @DisplayName("CONFIRMED -> CANCELLED transition succeeds and updates reservation status")
    void cancelFromConfirmedTransitionsToCancelled() {
        Reservation reservation = createReservationWithStatus(ReservationStatus.CONFIRMED);

        stateRegistry.getState(reservation.getStatus()).cancel(reservation);

        assertEquals(ReservationStatus.CANCELLED, reservation.getStatus());
    }

    @Test
    @DisplayName("CONFIRMED -> CONFIRMED throws InvalidReservationStateTransitionException")
    void confirmFromConfirmedThrowsException() {
        assertInvalidTransition(
                ReservationStatus.CONFIRMED,
                ReservationStatus.CONFIRMED,
                ReservationState::confirm
        );
    }

    @Test
    @DisplayName("CONFIRMED -> REJECTED throws InvalidReservationStateTransitionException")
    void rejectFromConfirmedThrowsException() {
        assertInvalidTransition(
                ReservationStatus.CONFIRMED,
                ReservationStatus.REJECTED,
                ReservationState::reject
        );
    }

    @Test
    @DisplayName("REJECTED -> CONFIRMED throws InvalidReservationStateTransitionException")
    void confirmFromRejectedThrowsException() {
        assertInvalidTransition(
                ReservationStatus.REJECTED,
                ReservationStatus.CONFIRMED,
                ReservationState::confirm
        );
    }

    @Test
    @DisplayName("REJECTED -> REJECTED throws InvalidReservationStateTransitionException")
    void rejectFromRejectedThrowsException() {
        assertInvalidTransition(
                ReservationStatus.REJECTED,
                ReservationStatus.REJECTED,
                ReservationState::reject
        );
    }

    @Test
    @DisplayName("REJECTED -> CANCELLED throws InvalidReservationStateTransitionException")
    void cancelFromRejectedThrowsException() {
        assertInvalidTransition(
                ReservationStatus.REJECTED,
                ReservationStatus.CANCELLED,
                ReservationState::cancel
        );
    }

    @Test
    @DisplayName("CANCELLED -> CONFIRMED throws InvalidReservationStateTransitionException")
    void confirmFromCancelledThrowsException() {
        assertInvalidTransition(
                ReservationStatus.CANCELLED,
                ReservationStatus.CONFIRMED,
                ReservationState::confirm
        );
    }

    @Test
    @DisplayName("CANCELLED -> REJECTED throws InvalidReservationStateTransitionException")
    void rejectFromCancelledThrowsException() {
        assertInvalidTransition(
                ReservationStatus.CANCELLED,
                ReservationStatus.REJECTED,
                ReservationState::reject
        );
    }

    @Test
    @DisplayName("CANCELLED -> CANCELLED throws InvalidReservationStateTransitionException")
    void cancelFromCancelledThrowsException() {
        assertInvalidTransition(
                ReservationStatus.CANCELLED,
                ReservationStatus.CANCELLED,
                ReservationState::cancel
        );
    }

    @Test
    @DisplayName("Duplicate state registration throws IllegalStateException")
    void duplicateStateRegistrationThrowsIllegalStateException() {
        List<ReservationState> duplicateStates = List.of(
                new PendingReservationState(),
                new PendingReservationState()
        );

        assertThrows(IllegalStateException.class, () -> new ReservationStateRegistry(duplicateStates));
    }

    private void assertInvalidTransition(ReservationStatus initialStatus,
                                         ReservationStatus targetStatus,
                                         BiConsumer<ReservationState, Reservation> transitionAction) {
        Reservation reservation = createReservationWithStatus(initialStatus);
        ReservationState currentState = stateRegistry.getState(initialStatus);

        InvalidReservationStateTransitionException exception = assertThrows(
                InvalidReservationStateTransitionException.class,
                () -> transitionAction.accept(currentState, reservation)
        );

        assertEquals(initialStatus, reservation.getStatus());
        assertTrue(exception.getMessage().contains(initialStatus.name()));
        assertTrue(exception.getMessage().contains(targetStatus.name()));
    }

    private Reservation createReservationWithStatus(ReservationStatus initialStatus) {
        User client = new User("client@example.com", "hashed-password", "John Doe", UserRole.CLIENT);
        RestaurantTable table = new RestaurantTable("T1", TABLE_CAPACITY);
        Reservation reservation = new Reservation(
                client,
                table,
                START_TIME,
                END_TIME,
                GUEST_COUNT,
                "Window seat"
        );
        reservation.changeStatus(initialStatus);
        return reservation;
    }
}
