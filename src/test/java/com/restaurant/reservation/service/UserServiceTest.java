package com.restaurant.reservation.service;

import com.restaurant.reservation.entity.User;
import com.restaurant.reservation.entity.UserRole;
import com.restaurant.reservation.exception.BusinessRuleViolationException;
import com.restaurant.reservation.exception.DuplicateResourceException;
import com.restaurant.reservation.exception.ResourceNotFoundException;
import com.restaurant.reservation.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class UserServiceTest {

    private static final String RAW_PASSWORD = "StrongPassword123";
    private static final String ENCODED_PASSWORD = "$2a$10$encodedBcryptHashValue";

    @Mock
    private UserRepository userRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    private UserService userService;

    @BeforeEach
    void setUp() {
        userService = new UserService(userRepository, passwordEncoder);
    }

    @Test
    @DisplayName("Registering client normalizes email, encodes password, and assigns CLIENT role")
    void registerClientNormalizesEmailEncodesPasswordAndAssignsClientRole() {
        when(userRepository.existsByEmail("alice.smith@example.com")).thenReturn(false);
        when(passwordEncoder.encode(RAW_PASSWORD)).thenReturn(ENCODED_PASSWORD);
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> invocation.getArgument(0));

        User registeredUser = userService.registerClient(
                "  Alice.Smith@Example.COM  ",
                RAW_PASSWORD,
                "  Alice Smith  "
        );

        assertNotNull(registeredUser);
        assertEquals("alice.smith@example.com", registeredUser.getEmail());
        assertEquals(ENCODED_PASSWORD, registeredUser.getPasswordHash());
        assertEquals("Alice Smith", registeredUser.getFullName());
        assertEquals(UserRole.CLIENT, registeredUser.getRole());
        verify(passwordEncoder).encode(RAW_PASSWORD);
        verify(userRepository).save(any(User.class));
    }

    @Test
    @DisplayName("Registering client with duplicate email throws DuplicateResourceException")
    void registerClientWithDuplicateEmailThrowsDuplicateResourceException() {
        when(userRepository.existsByEmail("existing@example.com")).thenReturn(true);

        assertThrows(
                DuplicateResourceException.class,
                () -> userService.registerClient("  Existing@Example.COM ", RAW_PASSWORD, "Existing User")
        );

        verifyNoInteractions(passwordEncoder);
        verify(userRepository, never()).save(any(User.class));
    }

    @Test
    @DisplayName("Registering client with blank email throws BusinessRuleViolationException")
    void registerClientWithBlankEmailThrowsBusinessRuleViolationException() {
        assertThrows(
                BusinessRuleViolationException.class,
                () -> userService.registerClient("   ", RAW_PASSWORD, "Alice Smith")
        );

        verifyNoInteractions(userRepository, passwordEncoder);
    }

    @Test
    @DisplayName("Fetching non-existent user by id throws ResourceNotFoundException")
    void getUserByIdWhenMissingThrowsResourceNotFoundException() {
        Long unknownUserId = 404L;
        when(userRepository.findById(unknownUserId)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> userService.getUserById(unknownUserId));
    }
}
