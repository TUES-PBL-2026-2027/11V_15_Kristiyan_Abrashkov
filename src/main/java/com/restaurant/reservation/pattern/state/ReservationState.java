package com.restaurant.reservation.pattern.state;

import com.restaurant.reservation.entity.Reservation;
import com.restaurant.reservation.entity.ReservationStatus;
import com.restaurant.reservation.exception.InvalidReservationStateTransitionException;

import java.util.Objects;

public interface ReservationState {

    ReservationStatus getStatus();

    default void confirm(Reservation reservation) {
        Objects.requireNonNull(reservation, "reservation must not be null");
        throw new InvalidReservationStateTransitionException(getStatus(), ReservationStatus.CONFIRMED);
    }

    default void reject(Reservation reservation) {
        Objects.requireNonNull(reservation, "reservation must not be null");
        throw new InvalidReservationStateTransitionException(getStatus(), ReservationStatus.REJECTED);
    }

    default void cancel(Reservation reservation) {
        Objects.requireNonNull(reservation, "reservation must not be null");
        throw new InvalidReservationStateTransitionException(getStatus(), ReservationStatus.CANCELLED);
    }
}
