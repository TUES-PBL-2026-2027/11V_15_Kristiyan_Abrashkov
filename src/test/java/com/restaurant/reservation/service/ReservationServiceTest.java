package com.restaurant.reservation.service;

import com.restaurant.reservation.entity.Reservation;
import com.restaurant.reservation.entity.ReservationStatus;
import com.restaurant.reservation.entity.RestaurantTable;
import com.restaurant.reservation.entity.User;
import com.restaurant.reservation.entity.UserRole;
import com.restaurant.reservation.exception.BusinessRuleViolationException;
import com.restaurant.reservation.exception.ForbiddenOperationException;
import com.restaurant.reservation.exception.InvalidReservationStateTransitionException;
import com.restaurant.reservation.pattern.observer.ReservationStatusChangedEvent;
import com.restaurant.reservation.pattern.state.CancelledReservationState;
import com.restaurant.reservation.pattern.state.ConfirmedReservationState;
import com.restaurant.reservation.pattern.state.PendingReservationState;
import com.restaurant.reservation.pattern.state.RejectedReservationState;
import com.restaurant.reservation.pattern.state.ReservationStateRegistry;
import com.restaurant.reservation.repository.ReservationNotificationRepository;
import com.restaurant.reservation.repository.ReservationRepository;
import com.restaurant.reservation.repository.RestaurantTableRepository;
import com.restaurant.reservation.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ReservationServiceTest {

    private static final Long CLIENT_ID = 1L;
    private static final Long OTHER_CLIENT_ID = 2L;
    private static final Long ADMIN_ID = 99L;
    private static final Long TABLE_ID = 10L;
    private static final Long RESERVATION_ID = 100L;
    private static final int TABLE_CAPACITY = 4;
    private static final int VALID_GUEST_COUNT = 2;
    private static final int EXCESSIVE_GUEST_COUNT = 6;
    private static final Instant START_TIME = Instant.parse("2027-02-01T18:00:00Z");
    private static final Instant END_TIME = Instant.parse("2027-02-01T20:00:00Z");

    @Mock
    private ReservationRepository reservationRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private RestaurantTableRepository tableRepository;

    @Mock
    private ReservationNotificationRepository notificationRepository;

    @Mock
    private ApplicationEventPublisher eventPublisher;

    @Captor
    private ArgumentCaptor<ReservationStatusChangedEvent> eventCaptor;

    private ReservationService reservationService;

    @BeforeEach
    void setUp() {
        ReservationStateRegistry stateRegistry = new ReservationStateRegistry(List.of(
                new PendingReservationState(),
                new ConfirmedReservationState(),
                new RejectedReservationState(),
                new CancelledReservationState()
        ));
        reservationService = new ReservationService(
                reservationRepository,
                userRepository,
                tableRepository,
                notificationRepository,
                stateRegistry,
                eventPublisher
        );
    }

    @Test
    @DisplayName("Creating reservation with valid inputs saves and returns PENDING reservation")
    void createReservationSuccessSavesPendingReservation() {
        User client = createClient(CLIENT_ID, "client@example.com");
        RestaurantTable activeTable = createTable(TABLE_ID, "T1", TABLE_CAPACITY, true);

        when(userRepository.findById(CLIENT_ID)).thenReturn(Optional.of(client));
        when(tableRepository.findById(TABLE_ID)).thenReturn(Optional.of(activeTable));
        when(reservationRepository.existsOverlappingActiveReservation(TABLE_ID, START_TIME, END_TIME))
                .thenReturn(false);
        when(reservationRepository.save(any(Reservation.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        Reservation created = reservationService.createReservation(
                CLIENT_ID,
                TABLE_ID,
                START_TIME,
                END_TIME,
                VALID_GUEST_COUNT,
                "  Window seat  "
        );

        assertNotNull(created);
        assertEquals(ReservationStatus.PENDING, created.getStatus());
        assertSame(client, created.getUser());
        assertSame(activeTable, created.getTable());
        assertEquals(START_TIME, created.getStartTime());
        assertEquals(END_TIME, created.getEndTime());
        assertEquals(VALID_GUEST_COUNT, created.getGuestCount());
        assertEquals("Window seat", created.getComment());
        verify(reservationRepository).save(any(Reservation.class));
        verifyNoInteractions(eventPublisher);
    }

    @Test
    @DisplayName("Creating reservation with endTime before startTime throws BusinessRuleViolationException")
    void createReservationWithEndTimeBeforeStartTimeThrowsBusinessRuleViolationException() {
        Instant invalidEndTime = START_TIME.minusSeconds(3600);

        assertThrows(
                BusinessRuleViolationException.class,
                () -> reservationService.createReservation(
                        CLIENT_ID, TABLE_ID, START_TIME, invalidEndTime, VALID_GUEST_COUNT, null)
        );

        verifyNoInteractions(userRepository, tableRepository, reservationRepository, eventPublisher);
    }

    @Test
    @DisplayName("Creating reservation with endTime equal to startTime throws BusinessRuleViolationException")
    void createReservationWithEndTimeEqualToStartTimeThrowsBusinessRuleViolationException() {
        assertThrows(
                BusinessRuleViolationException.class,
                () -> reservationService.createReservation(
                        CLIENT_ID, TABLE_ID, START_TIME, START_TIME, VALID_GUEST_COUNT, null)
        );

        verifyNoInteractions(userRepository, tableRepository, reservationRepository, eventPublisher);
    }

    @Test
    @DisplayName("Creating reservation with zero guestCount throws BusinessRuleViolationException")
    void createReservationWithZeroGuestCountThrowsBusinessRuleViolationException() {
        assertThrows(
                BusinessRuleViolationException.class,
                () -> reservationService.createReservation(
                        CLIENT_ID, TABLE_ID, START_TIME, END_TIME, 0, null)
        );

        verifyNoInteractions(userRepository, tableRepository, reservationRepository, eventPublisher);
    }

    @Test
    @DisplayName("Creating reservation with negative guestCount throws BusinessRuleViolationException")
    void createReservationWithNegativeGuestCountThrowsBusinessRuleViolationException() {
        assertThrows(
                BusinessRuleViolationException.class,
                () -> reservationService.createReservation(
                        CLIENT_ID, TABLE_ID, START_TIME, END_TIME, -2, null)
        );

        verifyNoInteractions(userRepository, tableRepository, reservationRepository, eventPublisher);
    }

    @Test
    @DisplayName("Creating reservation for inactive table throws BusinessRuleViolationException")
    void createReservationForInactiveTableThrowsBusinessRuleViolationException() {
        User client = createClient(CLIENT_ID, "client@example.com");
        RestaurantTable inactiveTable = createTable(TABLE_ID, "T1", TABLE_CAPACITY, false);

        when(userRepository.findById(CLIENT_ID)).thenReturn(Optional.of(client));
        when(tableRepository.findById(TABLE_ID)).thenReturn(Optional.of(inactiveTable));

        assertThrows(
                BusinessRuleViolationException.class,
                () -> reservationService.createReservation(
                        CLIENT_ID, TABLE_ID, START_TIME, END_TIME, VALID_GUEST_COUNT, null)
        );

        verify(reservationRepository, never()).save(any(Reservation.class));
        verifyNoInteractions(eventPublisher);
    }

    @Test
    @DisplayName("Creating reservation with guestCount exceeding table capacity throws BusinessRuleViolationException")
    void createReservationExceedingTableCapacityThrowsBusinessRuleViolationException() {
        User client = createClient(CLIENT_ID, "client@example.com");
        RestaurantTable activeTable = createTable(TABLE_ID, "T1", TABLE_CAPACITY, true);

        when(userRepository.findById(CLIENT_ID)).thenReturn(Optional.of(client));
        when(tableRepository.findById(TABLE_ID)).thenReturn(Optional.of(activeTable));

        assertThrows(
                BusinessRuleViolationException.class,
                () -> reservationService.createReservation(
                        CLIENT_ID, TABLE_ID, START_TIME, END_TIME, EXCESSIVE_GUEST_COUNT, null)
        );

        verify(reservationRepository, never()).save(any(Reservation.class));
        verifyNoInteractions(eventPublisher);
    }

    @Test
    @DisplayName("Creating reservation overlapping an active reservation throws BusinessRuleViolationException")
    void createReservationWithOverlappingActiveReservationThrowsBusinessRuleViolationException() {
        User client = createClient(CLIENT_ID, "client@example.com");
        RestaurantTable activeTable = createTable(TABLE_ID, "T1", TABLE_CAPACITY, true);

        when(userRepository.findById(CLIENT_ID)).thenReturn(Optional.of(client));
        when(tableRepository.findById(TABLE_ID)).thenReturn(Optional.of(activeTable));
        when(reservationRepository.existsOverlappingActiveReservation(TABLE_ID, START_TIME, END_TIME))
                .thenReturn(true);

        assertThrows(
                BusinessRuleViolationException.class,
                () -> reservationService.createReservation(
                        CLIENT_ID, TABLE_ID, START_TIME, END_TIME, VALID_GUEST_COUNT, null)
        );

        verify(reservationRepository, never()).save(any(Reservation.class));
        verifyNoInteractions(eventPublisher);
    }

    @Test
    @DisplayName("Client viewing another user's reservation throws ForbiddenOperationException")
    void clientAccessingAnotherUsersReservationThrowsForbiddenOperationException() {
        Reservation otherUsersReservation = createReservation(RESERVATION_ID, CLIENT_ID, ReservationStatus.PENDING);
        when(reservationRepository.findByIdWithDetails(RESERVATION_ID))
                .thenReturn(Optional.of(otherUsersReservation));

        assertThrows(
                ForbiddenOperationException.class,
                () -> reservationService.getReservationById(RESERVATION_ID, OTHER_CLIENT_ID, UserRole.CLIENT)
        );
    }

    @Test
    @DisplayName("Client viewing another user's reservation notifications throws ForbiddenOperationException")
    void clientAccessingAnotherUsersReservationNotificationsThrowsForbiddenOperationException() {
        Reservation otherUsersReservation = createReservation(RESERVATION_ID, CLIENT_ID, ReservationStatus.PENDING);
        when(reservationRepository.findByIdWithDetails(RESERVATION_ID))
                .thenReturn(Optional.of(otherUsersReservation));

        assertThrows(
                ForbiddenOperationException.class,
                () -> reservationService.getReservationNotifications(RESERVATION_ID, OTHER_CLIENT_ID, UserRole.CLIENT)
        );

        verifyNoInteractions(notificationRepository);
    }

    @Test
    @DisplayName("Client cancelling another user's reservation throws ForbiddenOperationException")
    void clientCancellingAnotherUsersReservationThrowsForbiddenOperationException() {
        Reservation otherUsersReservation = createReservation(RESERVATION_ID, CLIENT_ID, ReservationStatus.PENDING);
        when(reservationRepository.findByIdWithDetails(RESERVATION_ID))
                .thenReturn(Optional.of(otherUsersReservation));

        assertThrows(
                ForbiddenOperationException.class,
                () -> reservationService.cancelReservation(RESERVATION_ID, OTHER_CLIENT_ID, UserRole.CLIENT)
        );

        assertEquals(ReservationStatus.PENDING, otherUsersReservation.getStatus());
        verify(reservationRepository, never()).save(any(Reservation.class));
        verifyNoInteractions(eventPublisher);
    }

    @Test
    @DisplayName("Client cancelling own PENDING reservation updates status to CANCELLED and publishes event")
    void clientCancellingOwnPendingReservationUpdatesStatusAndPublishesEvent() {
        Reservation pendingReservation = createReservation(RESERVATION_ID, CLIENT_ID, ReservationStatus.PENDING);
        when(reservationRepository.findByIdWithDetails(RESERVATION_ID))
                .thenReturn(Optional.of(pendingReservation));
        when(reservationRepository.save(pendingReservation)).thenReturn(pendingReservation);

        Reservation result = reservationService.cancelReservation(RESERVATION_ID, CLIENT_ID, UserRole.CLIENT);

        assertEquals(ReservationStatus.CANCELLED, result.getStatus());
        assertPublishedEvent(pendingReservation, ReservationStatus.PENDING, ReservationStatus.CANCELLED);
    }

    @Test
    @DisplayName("Client cancelling own CONFIRMED reservation updates status to CANCELLED and publishes event")
    void clientCancellingOwnConfirmedReservationUpdatesStatusAndPublishesEvent() {
        Reservation confirmedReservation = createReservation(RESERVATION_ID, CLIENT_ID, ReservationStatus.CONFIRMED);
        when(reservationRepository.findByIdWithDetails(RESERVATION_ID))
                .thenReturn(Optional.of(confirmedReservation));
        when(reservationRepository.save(confirmedReservation)).thenReturn(confirmedReservation);

        Reservation result = reservationService.cancelReservation(RESERVATION_ID, CLIENT_ID, UserRole.CLIENT);

        assertEquals(ReservationStatus.CANCELLED, result.getStatus());
        assertPublishedEvent(confirmedReservation, ReservationStatus.CONFIRMED, ReservationStatus.CANCELLED);
    }

    @Test
    @DisplayName("Admin confirming PENDING reservation updates status to CONFIRMED and publishes event")
    void adminConfirmingPendingReservationUpdatesStatusAndPublishesEvent() {
        Reservation pendingReservation = createReservation(RESERVATION_ID, CLIENT_ID, ReservationStatus.PENDING);
        when(reservationRepository.findByIdWithDetails(RESERVATION_ID))
                .thenReturn(Optional.of(pendingReservation));
        when(reservationRepository.save(pendingReservation)).thenReturn(pendingReservation);

        Reservation result = reservationService.confirmReservation(RESERVATION_ID);

        assertEquals(ReservationStatus.CONFIRMED, result.getStatus());
        assertPublishedEvent(pendingReservation, ReservationStatus.PENDING, ReservationStatus.CONFIRMED);
    }

    @Test
    @DisplayName("Admin rejecting PENDING reservation updates status to REJECTED and publishes event")
    void adminRejectingPendingReservationUpdatesStatusAndPublishesEvent() {
        Reservation pendingReservation = createReservation(RESERVATION_ID, CLIENT_ID, ReservationStatus.PENDING);
        when(reservationRepository.findByIdWithDetails(RESERVATION_ID))
                .thenReturn(Optional.of(pendingReservation));
        when(reservationRepository.save(pendingReservation)).thenReturn(pendingReservation);

        Reservation result = reservationService.rejectReservation(RESERVATION_ID);

        assertEquals(ReservationStatus.REJECTED, result.getStatus());
        assertPublishedEvent(pendingReservation, ReservationStatus.PENDING, ReservationStatus.REJECTED);
    }

    @Test
    @DisplayName("Admin cancelling another user's CONFIRMED reservation updates status to CANCELLED and publishes event")
    void adminCancellingAnotherUsersConfirmedReservationUpdatesStatusAndPublishesEvent() {
        Reservation confirmedReservation = createReservation(RESERVATION_ID, CLIENT_ID, ReservationStatus.CONFIRMED);
        when(reservationRepository.findByIdWithDetails(RESERVATION_ID))
                .thenReturn(Optional.of(confirmedReservation));
        when(reservationRepository.save(confirmedReservation)).thenReturn(confirmedReservation);

        Reservation result = reservationService.cancelReservation(RESERVATION_ID, ADMIN_ID, UserRole.ADMIN);

        assertEquals(ReservationStatus.CANCELLED, result.getStatus());
        assertPublishedEvent(confirmedReservation, ReservationStatus.CONFIRMED, ReservationStatus.CANCELLED);
    }

    @Test
    @DisplayName("Confirming already CANCELLED reservation throws InvalidReservationStateTransitionException and publishes no event")
    void confirmingCancelledReservationThrowsInvalidStateTransitionAndPublishesNoEvent() {
        Reservation cancelledReservation = createReservation(RESERVATION_ID, CLIENT_ID, ReservationStatus.CANCELLED);
        when(reservationRepository.findByIdWithDetails(RESERVATION_ID))
                .thenReturn(Optional.of(cancelledReservation));

        assertThrows(
                InvalidReservationStateTransitionException.class,
                () -> reservationService.confirmReservation(RESERVATION_ID)
        );

        assertEquals(ReservationStatus.CANCELLED, cancelledReservation.getStatus());
        verify(reservationRepository, never()).save(any(Reservation.class));
        verifyNoInteractions(eventPublisher);
    }

    @Test
    @DisplayName("Confirming already REJECTED reservation throws InvalidReservationStateTransitionException and publishes no event")
    void confirmingRejectedReservationThrowsInvalidStateTransitionAndPublishesNoEvent() {
        Reservation rejectedReservation = createReservation(RESERVATION_ID, CLIENT_ID, ReservationStatus.REJECTED);
        when(reservationRepository.findByIdWithDetails(RESERVATION_ID))
                .thenReturn(Optional.of(rejectedReservation));

        assertThrows(
                InvalidReservationStateTransitionException.class,
                () -> reservationService.confirmReservation(RESERVATION_ID)
        );

        assertEquals(ReservationStatus.REJECTED, rejectedReservation.getStatus());
        verify(reservationRepository, never()).save(any(Reservation.class));
        verifyNoInteractions(eventPublisher);
    }

    private void assertPublishedEvent(Reservation expectedReservation,
                                      ReservationStatus expectedPreviousStatus,
                                      ReservationStatus expectedNewStatus) {
        verify(eventPublisher).publishEvent(eventCaptor.capture());
        ReservationStatusChangedEvent publishedEvent = eventCaptor.getValue();
        assertSame(expectedReservation, publishedEvent.reservation());
        assertEquals(expectedPreviousStatus, publishedEvent.previousStatus());
        assertEquals(expectedNewStatus, publishedEvent.newStatus());
        assertNotNull(publishedEvent.occurredAt());
    }

    private User createClient(Long id, String email) {
        User user = new User(email, "hashed-password", "John Doe", UserRole.CLIENT);
        ReflectionTestUtils.setField(user, "id", id);
        return user;
    }

    private RestaurantTable createTable(Long id, String tableName, int capacity, boolean active) {
        RestaurantTable table = new RestaurantTable(tableName, capacity, active);
        ReflectionTestUtils.setField(table, "id", id);
        return table;
    }

    private Reservation createReservation(Long reservationId, Long ownerUserId, ReservationStatus status) {
        User owner = createClient(ownerUserId, "owner@example.com");
        RestaurantTable table = createTable(TABLE_ID, "T1", TABLE_CAPACITY, true);
        Reservation reservation = new Reservation(
                owner,
                table,
                START_TIME,
                END_TIME,
                VALID_GUEST_COUNT,
                "Dinner reservation"
        );
        ReflectionTestUtils.setField(reservation, "id", reservationId);
        reservation.changeStatus(status);
        return reservation;
    }
}
