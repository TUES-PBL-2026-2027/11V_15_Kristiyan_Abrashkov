package com.restaurant.reservation.exception;

import com.restaurant.reservation.entity.ReservationStatus;

import java.io.Serial;
import java.util.Objects;

public class InvalidReservationStateTransitionException extends RuntimeException {

    @Serial
    private static final long serialVersionUID = 1L;

    public InvalidReservationStateTransitionException(String message) {
        super(Objects.requireNonNull(message, "message must not be null"));
    }

    public InvalidReservationStateTransitionException(ReservationStatus currentStatus,
                                                      ReservationStatus targetStatus) {
        super(String.format(
                "Invalid reservation status transition from %s to %s.",
                Objects.requireNonNull(currentStatus, "currentStatus must not be null"),
                Objects.requireNonNull(targetStatus, "targetStatus must not be null")
        ));
    }
}
