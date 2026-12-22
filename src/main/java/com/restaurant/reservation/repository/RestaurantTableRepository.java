package com.restaurant.reservation.repository;

import com.restaurant.reservation.entity.RestaurantTable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface RestaurantTableRepository extends JpaRepository<RestaurantTable, Long> {

    boolean existsByTableName(String tableName);

    List<RestaurantTable> findByActiveTrueOrderByTableNameAsc();
}
