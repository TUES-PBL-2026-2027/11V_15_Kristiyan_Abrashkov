package com.restaurant.reservation.repository;

import com.restaurant.reservation.entity.Reservation;
import com.restaurant.reservation.entity.ReservationStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;

public interface ReservationRepository extends JpaRepository<Reservation, Long> {

    List<Reservation> findByUserIdOrderByStartTimeDesc(Long userId);

    List<Reservation> findByStatusOrderByStartTimeAsc(ReservationStatus status);

    List<Reservation> findAllByOrderByStartTimeDesc();

    /**
     * Two half-open intervals [start, end) overlap when each one starts before the other ends,
     * so back-to-back reservations are not reported as overlapping.
     */
    @Query("""
            SELECT COUNT(r) > 0
            FROM Reservation r
            WHERE r.table.id = :tableId
              AND r.status IN (com.restaurant.reservation.entity.ReservationStatus.PENDING,
                               com.restaurant.reservation.entity.ReservationStatus.CONFIRMED)
              AND r.startTime < :endTime
              AND r.endTime > :startTime
            """)
    boolean existsOverlappingActiveReservation(@Param("tableId") Long tableId,
                                               @Param("startTime") Instant startTime,
                                               @Param("endTime") Instant endTime);
}
