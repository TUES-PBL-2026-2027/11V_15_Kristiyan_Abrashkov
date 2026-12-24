package com.restaurant.reservation.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.Objects;

@Entity
@Table(name = "restaurant_tables")
public class RestaurantTable {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "table_name", nullable = false, unique = true, length = 50)
    private String tableName;

    @Column(name = "capacity", nullable = false)
    private Integer capacity;

    @Column(name = "is_active", nullable = false)
    private boolean active;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected RestaurantTable() {
        // Required by JPA.
    }

    /** Creates a new table that is active and accepts reservations immediately. */
    public RestaurantTable(String tableName, Integer capacity) {
        this(tableName, capacity, true);
    }

    public RestaurantTable(String tableName, Integer capacity, boolean active) {
        applyDetails(tableName, capacity, active);
    }

    public void updateDetails(String tableName, Integer capacity, boolean active) {
        applyDetails(tableName, capacity, active);
    }

    private void applyDetails(String tableName, Integer capacity, boolean active) {
        Objects.requireNonNull(tableName, "tableName must not be null");
        Objects.requireNonNull(capacity, "capacity must not be null");
        if (tableName.isBlank()) {
            throw new IllegalArgumentException("tableName must not be blank");
        }
        if (capacity <= 0) {
            throw new IllegalArgumentException("capacity must be greater than zero");
        }
        this.tableName = tableName;
        this.capacity = capacity;
        this.active = active;
    }

    @PrePersist
    void onCreate() {
        createdAt = Instant.now();
    }

    public Long getId() {
        return id;
    }

    public String getTableName() {
        return tableName;
    }

    public Integer getCapacity() {
        return capacity;
    }

    public boolean isActive() {
        return active;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
