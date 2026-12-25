package com.restaurant.reservation.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public record CreateTableRequest(
        @NotBlank(message = "Table name is required.")
        @Size(max = MAX_TABLE_NAME_LENGTH, message = "Table name must not exceed 50 characters.")
        String tableName,

        @NotNull(message = "Capacity is required.")
        @Positive(message = "Capacity must be greater than zero.")
        Integer capacity,

        Boolean active
) {
    public static final int MAX_TABLE_NAME_LENGTH = 50;

    public CreateTableRequest {
        if (active == null) {
            active = Boolean.TRUE;
        }
    }
}
