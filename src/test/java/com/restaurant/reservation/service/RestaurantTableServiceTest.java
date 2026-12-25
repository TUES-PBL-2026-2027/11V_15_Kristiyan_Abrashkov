package com.restaurant.reservation.service;

import com.restaurant.reservation.entity.RestaurantTable;
import com.restaurant.reservation.exception.BusinessRuleViolationException;
import com.restaurant.reservation.exception.DuplicateResourceException;
import com.restaurant.reservation.repository.ReservationRepository;
import com.restaurant.reservation.repository.RestaurantTableRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RestaurantTableServiceTest {

    private static final int TABLE_CAPACITY = 4;
    private static final int SMALL_TABLE_CAPACITY = 2;
    private static final int LARGE_TABLE_CAPACITY = 6;
    private static final int REQUESTED_GUESTS = 4;
    private static final Instant START_TIME = Instant.parse("2027-02-01T18:00:00Z");
    private static final Instant END_TIME = Instant.parse("2027-02-01T20:00:00Z");

    @Mock
    private RestaurantTableRepository tableRepository;

    @Mock
    private ReservationRepository reservationRepository;

    private RestaurantTableService tableService;

    @BeforeEach
    void setUp() {
        tableService = new RestaurantTableService(tableRepository, reservationRepository);
    }

    @Test
    @DisplayName("Creating table with unique name trims name and saves table")
    void createTableSuccessTrimsNameAndSavesTable() {
        when(tableRepository.existsByTableName("Table A1")).thenReturn(false);
        when(tableRepository.save(any(RestaurantTable.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        RestaurantTable created = tableService.createTable("  Table A1  ", TABLE_CAPACITY, true);

        assertNotNull(created);
        assertEquals("Table A1", created.getTableName());
        assertEquals(TABLE_CAPACITY, created.getCapacity());
        assertTrue(created.isActive());
        verify(tableRepository).save(any(RestaurantTable.class));
    }

    @Test
    @DisplayName("Creating table with duplicate name throws DuplicateResourceException")
    void createTableWithDuplicateNameThrowsDuplicateResourceException() {
        when(tableRepository.existsByTableName("Table A1")).thenReturn(true);

        assertThrows(
                DuplicateResourceException.class,
                () -> tableService.createTable("  Table A1  ", TABLE_CAPACITY, true)
        );

        verify(tableRepository, never()).save(any(RestaurantTable.class));
    }

    @Test
    @DisplayName("Finding available tables filters out small and occupied tables")
    void getAvailableTablesReturnsOnlySuitableUnoccupiedActiveTables() {
        RestaurantTable smallTable = createTable(1L, "T1", SMALL_TABLE_CAPACITY);
        RestaurantTable availableTable = createTable(2L, "T2", TABLE_CAPACITY);
        RestaurantTable occupiedTable = createTable(3L, "T3", LARGE_TABLE_CAPACITY);

        when(tableRepository.findByActiveTrueOrderByTableNameAsc())
                .thenReturn(List.of(smallTable, availableTable, occupiedTable));
        when(reservationRepository.existsOverlappingActiveReservation(2L, START_TIME, END_TIME))
                .thenReturn(false);
        when(reservationRepository.existsOverlappingActiveReservation(3L, START_TIME, END_TIME))
                .thenReturn(true);

        List<RestaurantTable> available = tableService.getAvailableTables(START_TIME, END_TIME, REQUESTED_GUESTS);

        assertEquals(List.of(availableTable), available);
    }

    @Test
    @DisplayName("Finding available tables with endTime before or equal to startTime throws BusinessRuleViolationException")
    void getAvailableTablesWithInvalidTimeIntervalThrowsBusinessRuleViolationException() {
        Instant earlierTime = START_TIME.minusSeconds(1800);

        assertThrows(
                BusinessRuleViolationException.class,
                () -> tableService.getAvailableTables(START_TIME, earlierTime, REQUESTED_GUESTS)
        );
        assertThrows(
                BusinessRuleViolationException.class,
                () -> tableService.getAvailableTables(START_TIME, START_TIME, REQUESTED_GUESTS)
        );

        verifyNoInteractions(tableRepository, reservationRepository);
    }

    @Test
    @DisplayName("Finding available tables with non-positive guestCount throws BusinessRuleViolationException")
    void getAvailableTablesWithNonPositiveGuestCountThrowsBusinessRuleViolationException() {
        assertThrows(
                BusinessRuleViolationException.class,
                () -> tableService.getAvailableTables(START_TIME, END_TIME, 0)
        );
        assertThrows(
                BusinessRuleViolationException.class,
                () -> tableService.getAvailableTables(START_TIME, END_TIME, -3)
        );

        verifyNoInteractions(tableRepository, reservationRepository);
    }

    private RestaurantTable createTable(Long id, String name, int capacity) {
        RestaurantTable table = new RestaurantTable(name, capacity, true);
        ReflectionTestUtils.setField(table, "id", id);
        return table;
    }
}
