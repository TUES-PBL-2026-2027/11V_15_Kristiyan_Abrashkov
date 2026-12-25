package com.restaurant.reservation.dto;

import com.restaurant.reservation.entity.User;
import com.restaurant.reservation.entity.UserRole;

import java.time.Instant;
import java.util.Objects;

public record UserResponse(
        Long id,
        String email,
        String fullName,
        UserRole role,
        Instant createdAt
) {
    public static UserResponse from(User user) {
        Objects.requireNonNull(user, "user must not be null");
        return new UserResponse(
                user.getId(),
                user.getEmail(),
                user.getFullName(),
                user.getRole(),
                user.getCreatedAt()
        );
    }
}
