package com.restaurant.reservation.controller;

import com.restaurant.reservation.dto.TableResponse;
import com.restaurant.reservation.service.RestaurantTableService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.List;
import java.util.Objects;

@RestController
@RequestMapping("/api/tables")
public class TableController {

    private final RestaurantTableService tableService;

    public TableController(RestaurantTableService tableService) {
        this.tableService = Objects.requireNonNull(tableService, "tableService must not be null");
    }

    @GetMapping
    public ResponseEntity<List<TableResponse>> getActiveTables() {
        List<TableResponse> tables = tableService.getActiveTables().stream()
                .map(TableResponse::from)
                .toList();
        return ResponseEntity.ok(tables);
    }

    @GetMapping("/available")
    public ResponseEntity<List<TableResponse>> getAvailableTables(
            @RequestParam("startTime") Instant startTime,
            @RequestParam("endTime") Instant endTime,
            @RequestParam("guestCount") Integer guestCount) {
        List<TableResponse> availableTables = tableService.getAvailableTables(startTime, endTime, guestCount)
                .stream()
                .map(TableResponse::from)
                .toList();
        return ResponseEntity.ok(availableTables);
    }
}
