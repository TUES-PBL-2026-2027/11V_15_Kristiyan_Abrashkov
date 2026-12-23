package com.restaurant.reservation.pattern.state;

import com.restaurant.reservation.entity.ReservationStatus;
import org.springframework.stereotype.Component;

import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

@Component
public class ReservationStateRegistry {

    private final Map<ReservationStatus, ReservationState> statesByStatus;

    public ReservationStateRegistry(List<ReservationState> states) {
        Objects.requireNonNull(states, "states must not be null");

        EnumMap<ReservationStatus, ReservationState> registry = new EnumMap<>(ReservationStatus.class);
        for (ReservationState state : states) {
            Objects.requireNonNull(state, "state must not be null");
            ReservationStatus status = Objects.requireNonNull(
                    state.getStatus(), "state.getStatus() must not be null");
            ReservationState duplicate = registry.put(status, state);
            if (duplicate != null) {
                throw new IllegalStateException("Duplicate ReservationState registered for status: " + status);
            }
        }
        this.statesByStatus = Collections.unmodifiableMap(registry);
    }

    public ReservationState getState(ReservationStatus status) {
        Objects.requireNonNull(status, "status must not be null");
        ReservationState state = statesByStatus.get(status);
        if (state == null) {
            throw new IllegalStateException("No ReservationState registered for status: " + status);
        }
        return state;
    }
}
