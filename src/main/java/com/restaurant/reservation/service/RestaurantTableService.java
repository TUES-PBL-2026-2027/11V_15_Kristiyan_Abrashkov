package com.restaurant.reservation.service;

import com.restaurant.reservation.entity.RestaurantTable;
import com.restaurant.reservation.exception.BusinessRuleViolationException;
import com.restaurant.reservation.exception.DuplicateResourceException;
import com.restaurant.reservation.exception.ResourceNotFoundException;
import com.restaurant.reservation.repository.ReservationRepository;
import com.restaurant.reservation.repository.RestaurantTableRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Objects;

@Service
public class RestaurantTableService {

    private final RestaurantTableRepository tableRepository;
    private final ReservationRepository reservationRepository;

    public RestaurantTableService(RestaurantTableRepository tableRepository,
                                  ReservationRepository reservationRepository) {
        this.tableRepository = Objects.requireNonNull(tableRepository, "tableRepository must not be null");
        this.reservationRepository = Objects.requireNonNull(
                reservationRepository, "reservationRepository must not be null");
    }

    @Transactional
    public RestaurantTable createTable(String tableName, Integer capacity, boolean active) {
        String normalizedName = normalizeTableName(tableName);
        validateCapacity(capacity);

        if (tableRepository.existsByTableName(normalizedName)) {
            throw new DuplicateResourceException("Restaurant table already exists with name: " + normalizedName);
        }

        RestaurantTable table = new RestaurantTable(normalizedName, capacity, active);
        return tableRepository.save(table);
    }

    @Transactional
    public RestaurantTable updateTable(Long tableId, String tableName, Integer capacity, boolean active) {
        String normalizedName = normalizeTableName(tableName);
        validateCapacity(capacity);

        RestaurantTable table = findTableOrThrow(tableId);
        if (!table.getTableName().equals(normalizedName) && tableRepository.existsByTableName(normalizedName)) {
            throw new DuplicateResourceException("Restaurant table already exists with name: " + normalizedName);
        }

        table.updateDetails(normalizedName, capacity, active);
        return tableRepository.save(table);
    }

    @Transactional
    public void deleteTable(Long tableId) {
        RestaurantTable table = findTableOrThrow(tableId);
        tableRepository.delete(table);
    }

    @Transactional(readOnly = true)
    public List<RestaurantTable> getAllTables() {
        return tableRepository.findAll();
    }

    @Transactional(readOnly = true)
    public List<RestaurantTable> getActiveTables() {
        return tableRepository.findByActiveTrueOrderByTableNameAsc();
    }

    @Transactional(readOnly = true)
    public RestaurantTable getTableById(Long tableId) {
        return findTableOrThrow(tableId);
    }

    @Transactional(readOnly = true)
    public List<RestaurantTable> getAvailableTables(Instant startTime, Instant endTime, Integer guestCount) {
        validateTimeRange(startTime, endTime);
        validateGuestCount(guestCount);

        return tableRepository.findByActiveTrueOrderByTableNameAsc().stream()
                .filter(table -> table.getCapacity() >= guestCount)
                .filter(table -> !reservationRepository.existsOverlappingActiveReservation(
                        table.getId(), startTime, endTime))
                .toList();
    }

    private RestaurantTable findTableOrThrow(Long tableId) {
        Objects.requireNonNull(tableId, "tableId must not be null");
        return tableRepository.findById(tableId)
                .orElseThrow(() -> new ResourceNotFoundException("Restaurant table not found with id: " + tableId));
    }

    private String normalizeTableName(String tableName) {
        if (tableName == null || tableName.isBlank()) {
            throw new BusinessRuleViolationException("Table name must not be blank.");
        }
        return tableName.trim();
    }

    private void validateCapacity(Integer capacity) {
        if (capacity == null || capacity <= 0) {
            throw new BusinessRuleViolationException("Table capacity must be greater than zero.");
        }
    }

    private void validateTimeRange(Instant startTime, Instant endTime) {
        if (startTime == null || endTime == null || !endTime.isAfter(startTime)) {
            throw new BusinessRuleViolationException("End time must be after start time.");
        }
    }

    private void validateGuestCount(Integer guestCount) {
        if (guestCount == null || guestCount <= 0) {
            throw new BusinessRuleViolationException("Guest count must be greater than zero.");
        }
    }
}
