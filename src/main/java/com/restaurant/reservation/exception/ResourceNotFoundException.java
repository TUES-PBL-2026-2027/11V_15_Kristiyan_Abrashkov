package com.restaurant.reservation.exception;

import java.io.Serial;
import java.util.Objects;

public class ResourceNotFoundException extends RuntimeException {

    @Serial
    private static final long serialVersionUID = 1L;

    public ResourceNotFoundException(String message) {
        super(Objects.requireNonNull(message, "message must not be null"));
    }
}
