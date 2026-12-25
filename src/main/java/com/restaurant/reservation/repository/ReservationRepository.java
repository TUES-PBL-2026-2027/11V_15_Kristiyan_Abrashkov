package com.restaurant.reservation.repository;

import com.restaurant.reservation.entity.Reservation;
import com.restaurant.reservation.entity.ReservationStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface ReservationRepository extends JpaRepository<Reservation, Long> {

    @Query("""
            SELECT r
            FROM Reservation r
            JOIN FETCH r.user
            JOIN FETCH r.table
            WHERE r.id = :id
            """)
    Optional<Reservation> findByIdWithDetails(@Param("id") Long id);

    @Query("""
            SELECT r
            FROM Reservation r
            JOIN FETCH r.user
            JOIN FETCH r.table
            WHERE r.user.id = :userId
            ORDER BY r.startTime DESC
            """)
    List<Reservation> findByUserIdOrderByStartTimeDesc(@Param("userId") Long userId);

    @Query("""
            SELECT r
            FROM Reservation r
            JOIN FETCH r.user
            JOIN FETCH r.table
            WHERE r.status = :status
            ORDER BY r.startTime ASC
            """)
    List<Reservation> findByStatusOrderByStartTimeAsc(@Param("status") ReservationStatus status);

    @Query("""
            SELECT r
            FROM Reservation r
            JOIN FETCH r.user
            JOIN FETCH r.table
            ORDER BY r.startTime DESC
            """)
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
