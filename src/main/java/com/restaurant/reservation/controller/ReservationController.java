package com.restaurant.reservation.controller;

import com.restaurant.reservation.dto.CreateReservationRequest;
import com.restaurant.reservation.dto.NotificationResponse;
import com.restaurant.reservation.dto.ReservationResponse;
import com.restaurant.reservation.entity.Reservation;
import com.restaurant.reservation.security.CustomUserDetails;
import com.restaurant.reservation.service.ReservationService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Objects;

@RestController
@RequestMapping("/api/reservations")
public class ReservationController {

    private final ReservationService reservationService;

    public ReservationController(ReservationService reservationService) {
        this.reservationService = Objects.requireNonNull(
                reservationService, "reservationService must not be null");
    }

    @PostMapping
    public ResponseEntity<ReservationResponse> createReservation(
            @Valid @RequestBody CreateReservationRequest request,
            @AuthenticationPrincipal CustomUserDetails currentUser) {
        Reservation createdReservation = reservationService.createReservation(
                currentUser.getUserId(),
                request.tableId(),
                request.startTime(),
                request.endTime(),
                request.guestCount(),
                request.comment()
        );
        return ResponseEntity.status(HttpStatus.CREATED).body(ReservationResponse.from(createdReservation));
    }

    @GetMapping("/my")
    public ResponseEntity<List<ReservationResponse>> getMyReservations(
            @AuthenticationPrincipal CustomUserDetails currentUser) {
        List<ReservationResponse> reservations = reservationService
                .getUserReservations(currentUser.getUserId())
                .stream()
                .map(ReservationResponse::from)
                .toList();
        return ResponseEntity.ok(reservations);
    }

    @GetMapping("/{id}")
    public ResponseEntity<ReservationResponse> getReservationById(
            @PathVariable("id") Long id,
            @AuthenticationPrincipal CustomUserDetails currentUser) {
        Reservation reservation = reservationService.getReservationById(
                id,
                currentUser.getUserId(),
                currentUser.getRole()
        );
        return ResponseEntity.ok(ReservationResponse.from(reservation));
    }

    @PatchMapping("/{id}/cancel")
    public ResponseEntity<ReservationResponse> cancelReservation(
            @PathVariable("id") Long id,
            @AuthenticationPrincipal CustomUserDetails currentUser) {
        Reservation cancelledReservation = reservationService.cancelReservation(
                id,
                currentUser.getUserId(),
                currentUser.getRole()
        );
        return ResponseEntity.ok(ReservationResponse.from(cancelledReservation));
    }

    @GetMapping("/{id}/notifications")
    public ResponseEntity<List<NotificationResponse>> getReservationNotifications(
            @PathVariable("id") Long id,
            @AuthenticationPrincipal CustomUserDetails currentUser) {
        List<NotificationResponse> notifications = reservationService
                .getReservationNotifications(id, currentUser.getUserId(), currentUser.getRole())
                .stream()
                .map(NotificationResponse::from)
                .toList();
        return ResponseEntity.ok(notifications);
    }
}
