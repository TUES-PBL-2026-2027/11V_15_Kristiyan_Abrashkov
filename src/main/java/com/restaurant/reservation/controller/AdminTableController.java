package com.restaurant.reservation.controller;

import com.restaurant.reservation.dto.CreateTableRequest;
import com.restaurant.reservation.dto.TableResponse;
import com.restaurant.reservation.dto.UpdateTableRequest;
import com.restaurant.reservation.entity.RestaurantTable;
import com.restaurant.reservation.service.RestaurantTableService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Objects;

@RestController
@RequestMapping("/api/admin/tables")
public class AdminTableController {

    private final RestaurantTableService tableService;

    public AdminTableController(RestaurantTableService tableService) {
        this.tableService = Objects.requireNonNull(tableService, "tableService must not be null");
    }

    @GetMapping
    public ResponseEntity<List<TableResponse>> getAllTables() {
        List<TableResponse> tables = tableService.getAllTables().stream()
                .map(TableResponse::from)
                .toList();
        return ResponseEntity.ok(tables);
    }

    @PostMapping
    public ResponseEntity<TableResponse> createTable(@Valid @RequestBody CreateTableRequest request) {
        RestaurantTable createdTable = tableService.createTable(
                request.tableName(),
                request.capacity(),
                request.active()
        );
        return ResponseEntity.status(HttpStatus.CREATED).body(TableResponse.from(createdTable));
    }

    @PutMapping("/{id}")
    public ResponseEntity<TableResponse> updateTable(
            @PathVariable("id") Long id,
            @Valid @RequestBody UpdateTableRequest request) {
        RestaurantTable updatedTable = tableService.updateTable(
                id,
                request.tableName(),
                request.capacity(),
                request.active()
        );
        return ResponseEntity.ok(TableResponse.from(updatedTable));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteTable(@PathVariable("id") Long id) {
        tableService.deleteTable(id);
        return ResponseEntity.noContent().build();
    }
}
