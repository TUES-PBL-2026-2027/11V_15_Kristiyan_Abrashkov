package com.restaurant.reservation.pattern.state;

import com.restaurant.reservation.entity.ReservationStatus;
import org.springframework.stereotype.Component;

@Component
public class CancelledReservationState implements ReservationState {

    @Override
    public ReservationStatus getStatus() {
        return ReservationStatus.CANCELLED;
    }
}
