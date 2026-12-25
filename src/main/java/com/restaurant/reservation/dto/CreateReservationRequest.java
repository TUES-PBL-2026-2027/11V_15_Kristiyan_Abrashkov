package com.restaurant.reservation.dto;

import jakarta.validation.constraints.Future;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.time.Instant;

public record CreateReservationRequest(
        @NotNull(message = "Table ID is required.")
        @Positive(message = "Table ID must be positive.")
        Long tableId,

        @NotNull(message = "Start time is required.")
        @Future(message = "Start time must be in the future.")
        Instant startTime,

        @NotNull(message = "End time is required.")
        @Future(message = "End time must be in the future.")
        Instant endTime,

        @NotNull(message = "Guest count is required.")
        @Positive(message = "Guest count must be greater than zero.")
        Integer guestCount,

        @Size(max = MAX_COMMENT_LENGTH, message = "Comment must not exceed 500 characters.")
        String comment
) {
    public static final int MAX_COMMENT_LENGTH = 500;
}
