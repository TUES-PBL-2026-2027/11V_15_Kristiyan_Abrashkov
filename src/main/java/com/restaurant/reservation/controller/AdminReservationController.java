package com.restaurant.reservation.controller;

import com.restaurant.reservation.dto.ReservationResponse;
import com.restaurant.reservation.entity.Reservation;
import com.restaurant.reservation.entity.ReservationStatus;
import com.restaurant.reservation.security.CustomUserDetails;
import com.restaurant.reservation.service.ReservationService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Objects;

@RestController
@RequestMapping("/api/admin/reservations")
public class AdminReservationController {

    private final ReservationService reservationService;

    public AdminReservationController(ReservationService reservationService) {
        this.reservationService = Objects.requireNonNull(
                reservationService, "reservationService must not be null");
    }

    @GetMapping
    public ResponseEntity<List<ReservationResponse>> getReservations(
            @RequestParam(value = "status", required = false) ReservationStatus status) {
        List<Reservation> reservations = (status != null)
                ? reservationService.getReservationsByStatus(status)
                : reservationService.getAllReservations();
        List<ReservationResponse> response = reservations.stream()
                .map(ReservationResponse::from)
                .toList();
        return ResponseEntity.ok(response);
    }

    @PatchMapping("/{id}/confirm")
    public ResponseEntity<ReservationResponse> confirmReservation(@PathVariable("id") Long id) {
        Reservation confirmedReservation = reservationService.confirmReservation(id);
        return ResponseEntity.ok(ReservationResponse.from(confirmedReservation));
    }

    @PatchMapping("/{id}/reject")
    public ResponseEntity<ReservationResponse> rejectReservation(@PathVariable("id") Long id) {
        Reservation rejectedReservation = reservationService.rejectReservation(id);
        return ResponseEntity.ok(ReservationResponse.from(rejectedReservation));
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
}
