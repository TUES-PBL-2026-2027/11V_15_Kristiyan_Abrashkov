package com.restaurant.reservation.controller;

import com.restaurant.reservation.dto.RegisterRequest;
import com.restaurant.reservation.dto.UserResponse;
import com.restaurant.reservation.entity.User;
import com.restaurant.reservation.security.CustomUserDetails;
import com.restaurant.reservation.service.UserService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Objects;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final UserService userService;

    public AuthController(UserService userService) {
        this.userService = Objects.requireNonNull(userService, "userService must not be null");
    }

    @PostMapping("/register")
    public ResponseEntity<UserResponse> register(@Valid @RequestBody RegisterRequest request) {
        User registeredUser = userService.registerClient(
                request.email(),
                request.password(),
                request.fullName()
        );
        return ResponseEntity.status(HttpStatus.CREATED).body(UserResponse.from(registeredUser));
    }

    @GetMapping("/me")
    public ResponseEntity<UserResponse> getCurrentUser(
            @AuthenticationPrincipal CustomUserDetails currentUser) {
        User user = userService.getUserById(currentUser.getUserId());
        return ResponseEntity.ok(UserResponse.from(user));
    }
}
