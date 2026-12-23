package com.restaurant.reservation.pattern.state;

import com.restaurant.reservation.entity.Reservation;
import com.restaurant.reservation.entity.ReservationStatus;
import org.springframework.stereotype.Component;

import java.util.Objects;

@Component
public class ConfirmedReservationState implements ReservationState {

    @Override
    public ReservationStatus getStatus() {
        return ReservationStatus.CONFIRMED;
    }

    @Override
    public void cancel(Reservation reservation) {
        Objects.requireNonNull(reservation, "reservation must not be null")
                .changeStatus(ReservationStatus.CANCELLED);
    }
}
