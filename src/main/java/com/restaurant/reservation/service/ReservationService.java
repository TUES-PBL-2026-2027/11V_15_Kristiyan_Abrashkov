package com.restaurant.reservation.service;

import com.restaurant.reservation.entity.Reservation;
import com.restaurant.reservation.entity.ReservationNotification;
import com.restaurant.reservation.entity.ReservationStatus;
import com.restaurant.reservation.entity.RestaurantTable;
import com.restaurant.reservation.entity.User;
import com.restaurant.reservation.entity.UserRole;
import com.restaurant.reservation.exception.BusinessRuleViolationException;
import com.restaurant.reservation.exception.ForbiddenOperationException;
import com.restaurant.reservation.exception.ResourceNotFoundException;
import com.restaurant.reservation.pattern.observer.ReservationStatusChangedEvent;
import com.restaurant.reservation.pattern.state.ReservationState;
import com.restaurant.reservation.pattern.state.ReservationStateRegistry;
import com.restaurant.reservation.repository.ReservationNotificationRepository;
import com.restaurant.reservation.repository.ReservationRepository;
import com.restaurant.reservation.repository.RestaurantTableRepository;
import com.restaurant.reservation.repository.UserRepository;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.function.BiConsumer;

@Service
public class ReservationService {

    private final ReservationRepository reservationRepository;
    private final UserRepository userRepository;
    private final RestaurantTableRepository tableRepository;
    private final ReservationNotificationRepository notificationRepository;
    private final ReservationStateRegistry stateRegistry;
    private final ApplicationEventPublisher eventPublisher;

    public ReservationService(ReservationRepository reservationRepository,
                              UserRepository userRepository,
                              RestaurantTableRepository tableRepository,
                              ReservationNotificationRepository notificationRepository,
                              ReservationStateRegistry stateRegistry,
                              ApplicationEventPublisher eventPublisher) {
        this.reservationRepository = Objects.requireNonNull(
                reservationRepository, "reservationRepository must not be null");
        this.userRepository = Objects.requireNonNull(
                userRepository, "userRepository must not be null");
        this.tableRepository = Objects.requireNonNull(
                tableRepository, "tableRepository must not be null");
        this.notificationRepository = Objects.requireNonNull(
                notificationRepository, "notificationRepository must not be null");
        this.stateRegistry = Objects.requireNonNull(
                stateRegistry, "stateRegistry must not be null");
        this.eventPublisher = Objects.requireNonNull(
                eventPublisher, "eventPublisher must not be null");
    }

    @Transactional
    public Reservation createReservation(Long userId,
                                         Long tableId,
                                         Instant startTime,
                                         Instant endTime,
                                         Integer guestCount,
                                         String comment) {
        Objects.requireNonNull(userId, "userId must not be null");
        Objects.requireNonNull(tableId, "tableId must not be null");
        validateTimeRange(startTime, endTime);
        validateGuestCount(guestCount);

        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found with id: " + userId));
        RestaurantTable table = tableRepository.findById(tableId)
                .orElseThrow(() -> new ResourceNotFoundException("Restaurant table not found with id: " + tableId));

        validateTableEligibility(table, guestCount, startTime, endTime);

        String normalizedComment = normalizeComment(comment);
        Reservation reservation = new Reservation(user, table, startTime, endTime, guestCount, normalizedComment);
        return initializeAssociations(reservationRepository.save(reservation));
    }

    @Transactional(readOnly = true)
    public Reservation getReservationById(Long reservationId) {
        return findReservationOrThrow(reservationId);
    }

    @Transactional(readOnly = true)
    public Reservation getReservationById(Long reservationId,
                                          Long requesterUserId,
                                          UserRole requesterRole) {
        Objects.requireNonNull(requesterUserId, "requesterUserId must not be null");
        Objects.requireNonNull(requesterRole, "requesterRole must not be null");

        Reservation reservation = findReservationOrThrow(reservationId);
        verifyReservationAccess(reservation, requesterUserId, requesterRole);
        return reservation;
    }

    @Transactional(readOnly = true)
    public List<Reservation> getUserReservations(Long userId) {
        Objects.requireNonNull(userId, "userId must not be null");
        return initializeAllAssociations(reservationRepository.findByUserIdOrderByStartTimeDesc(userId));
    }

    @Transactional(readOnly = true)
    public List<Reservation> getAllReservations() {
        return initializeAllAssociations(reservationRepository.findAllByOrderByStartTimeDesc());
    }

    @Transactional(readOnly = true)
    public List<Reservation> getReservationsByStatus(ReservationStatus status) {
        Objects.requireNonNull(status, "status must not be null");
        return initializeAllAssociations(reservationRepository.findByStatusOrderByStartTimeAsc(status));
    }

    @Transactional(readOnly = true)
    public List<ReservationNotification> getReservationNotifications(Long reservationId,
                                                                     Long requesterUserId,
                                                                     UserRole requesterRole) {
        Objects.requireNonNull(requesterUserId, "requesterUserId must not be null");
        Objects.requireNonNull(requesterRole, "requesterRole must not be null");

        Reservation reservation = findReservationOrThrow(reservationId);
        verifyReservationAccess(reservation, requesterUserId, requesterRole);
        List<ReservationNotification> notifications =
                notificationRepository.findByReservationIdOrderByCreatedAtDesc(reservationId);
        notifications.forEach(notification -> notification.getReservation().getId());
        return notifications;
    }

    @Transactional
    public Reservation confirmReservation(Long reservationId) {
        Reservation reservation = findReservationOrThrow(reservationId);
        return applyTransition(reservation, ReservationState::confirm);
    }

    @Transactional
    public Reservation rejectReservation(Long reservationId) {
        Reservation reservation = findReservationOrThrow(reservationId);
        return applyTransition(reservation, ReservationState::reject);
    }

    @Transactional
    public Reservation cancelReservation(Long reservationId, Long requesterUserId, UserRole requesterRole) {
        Objects.requireNonNull(requesterUserId, "requesterUserId must not be null");
        Objects.requireNonNull(requesterRole, "requesterRole must not be null");

        Reservation reservation = findReservationOrThrow(reservationId);
        verifyReservationAccess(reservation, requesterUserId, requesterRole);
        return applyTransition(reservation, ReservationState::cancel);
    }

    private Reservation applyTransition(Reservation reservation,
                                        BiConsumer<ReservationState, Reservation> transitionAction) {
        ReservationStatus previousStatus = reservation.getStatus();
        ReservationState currentState = stateRegistry.getState(previousStatus);

        transitionAction.accept(currentState, reservation);
        ReservationStatus newStatus = reservation.getStatus();

        Reservation savedReservation = initializeAssociations(reservationRepository.save(reservation));
        eventPublisher.publishEvent(new ReservationStatusChangedEvent(
                savedReservation,
                previousStatus,
                newStatus,
                Instant.now()
        ));
        return savedReservation;
    }

    private Reservation findReservationOrThrow(Long reservationId) {
        Objects.requireNonNull(reservationId, "reservationId must not be null");
        Reservation reservation = reservationRepository.findByIdWithDetails(reservationId)
                .orElseThrow(() -> new ResourceNotFoundException("Reservation not found with id: " + reservationId));
        return initializeAssociations(reservation);
    }

    /**
     * Ensures lazy many-to-one associations are initialized within the active transaction
     * because open-in-view is disabled and controllers map entities to DTOs after transaction exit.
     */
    private Reservation initializeAssociations(Reservation reservation) {
        reservation.getUser().getFullName();
        reservation.getTable().getTableName();
        return reservation;
    }

    private List<Reservation> initializeAllAssociations(List<Reservation> reservations) {
        reservations.forEach(this::initializeAssociations);
        return reservations;
    }

    private void verifyReservationAccess(Reservation reservation, Long requesterUserId, UserRole requesterRole) {
        if (requesterRole == UserRole.CLIENT && !Objects.equals(reservation.getUser().getId(), requesterUserId)) {
            throw new ForbiddenOperationException(
                    "Client is not allowed to access or modify another user's reservation.");
        }
    }

    private void validateTableEligibility(RestaurantTable table,
                                          Integer guestCount,
                                          Instant startTime,
                                          Instant endTime) {
        if (!table.isActive()) {
            throw new BusinessRuleViolationException(
                    "Cannot create reservation for inactive table: " + table.getTableName());
        }
        if (guestCount > table.getCapacity()) {
            throw new BusinessRuleViolationException(String.format(
                    "Guest count (%d) exceeds capacity (%d) of table %s.",
                    guestCount, table.getCapacity(), table.getTableName()
            ));
        }
        if (reservationRepository.existsOverlappingActiveReservation(table.getId(), startTime, endTime)) {
            throw new BusinessRuleViolationException(
                    "Table " + table.getTableName() + " already has an overlapping active reservation.");
        }
    }

    private void validateTimeRange(Instant startTime, Instant endTime) {
        if (startTime == null || endTime == null || !endTime.isAfter(startTime)) {
            throw new BusinessRuleViolationException("Reservation end time must be after start time.");
        }
    }

    private void validateGuestCount(Integer guestCount) {
        if (guestCount == null || guestCount <= 0) {
            throw new BusinessRuleViolationException("Guest count must be greater than zero.");
        }
    }

    private String normalizeComment(String comment) {
        if (comment == null || comment.isBlank()) {
            return null;
        }
        return comment.trim();
    }
}
