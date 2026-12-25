package com.restaurant.reservation.repository;

import com.restaurant.reservation.entity.ReservationNotification;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface ReservationNotificationRepository extends JpaRepository<ReservationNotification, Long> {

    @Query("""
            SELECT n
            FROM ReservationNotification n
            JOIN FETCH n.reservation
            WHERE n.reservation.id = :reservationId
            ORDER BY n.createdAt DESC
            """)
    List<ReservationNotification> findByReservationIdOrderByCreatedAtDesc(@Param("reservationId") Long reservationId);
}
