package com.restaurant.reservation.dto;

import com.restaurant.reservation.entity.RestaurantTable;

import java.time.Instant;
import java.util.Objects;

public record TableResponse(
        Long id,
        String tableName,
        Integer capacity,
        boolean active,
        Instant createdAt
) {
    public static TableResponse from(RestaurantTable table) {
        Objects.requireNonNull(table, "table must not be null");
        return new TableResponse(
                table.getId(),
                table.getTableName(),
                table.getCapacity(),
                table.isActive(),
                table.getCreatedAt()
        );
    }
}
