package com.restaurant.reservation.repository;

import com.restaurant.reservation.entity.ReservationNotification;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ReservationNotificationRepository extends JpaRepository<ReservationNotification, Long> {

    List<ReservationNotification> findByReservationIdOrderByCreatedAtDesc(Long reservationId);
}
