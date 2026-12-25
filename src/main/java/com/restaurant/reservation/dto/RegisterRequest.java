package com.restaurant.reservation.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record RegisterRequest(
        @NotBlank(message = "Email is required.")
        @Email(message = "Email must be a valid email address.")
        @Size(max = MAX_EMAIL_LENGTH, message = "Email must not exceed 255 characters.")
        String email,

        @NotBlank(message = "Password is required.")
        @Size(
                min = MIN_PASSWORD_LENGTH,
                max = MAX_PASSWORD_LENGTH,
                message = "Password must be between 8 and 72 characters."
        )
        String password,

        @NotBlank(message = "Full name is required.")
        @Size(max = MAX_FULL_NAME_LENGTH, message = "Full name must not exceed 120 characters.")
        String fullName
) {
    public static final int MAX_EMAIL_LENGTH = 255;
    public static final int MIN_PASSWORD_LENGTH = 8;
    public static final int MAX_PASSWORD_LENGTH = 72;
    public static final int MAX_FULL_NAME_LENGTH = 120;
}
