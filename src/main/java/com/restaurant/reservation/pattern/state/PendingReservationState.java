package com.restaurant.reservation.pattern.state;

import com.restaurant.reservation.entity.Reservation;
import com.restaurant.reservation.entity.ReservationStatus;
import org.springframework.stereotype.Component;

import java.util.Objects;

@Component
public class PendingReservationState implements ReservationState {

    @Override
    public ReservationStatus getStatus() {
        return ReservationStatus.PENDING;
    }

    @Override
    public void confirm(Reservation reservation) {
        Objects.requireNonNull(reservation, "reservation must not be null")
                .changeStatus(ReservationStatus.CONFIRMED);
    }

    @Override
    public void reject(Reservation reservation) {
        Objects.requireNonNull(reservation, "reservation must not be null")
                .changeStatus(ReservationStatus.REJECTED);
    }

    @Override
    public void cancel(Reservation reservation) {
        Objects.requireNonNull(reservation, "reservation must not be null")
                .changeStatus(ReservationStatus.CANCELLED);
    }
}
