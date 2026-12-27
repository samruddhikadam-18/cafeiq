package com.cafeiq.controller;

import com.cafeiq.model.CafeTable;
import com.cafeiq.service.TableService;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/tables")
public class TableController {
    private final TableService tableService;

    public TableController(TableService tableService) {
        this.tableService = tableService;
    }

    @GetMapping
    public List<CafeTable> listAll() {
        return tableService.listAll();
    }

    @GetMapping("/available")
    public List<CafeTable> listAvailable() {
        return tableService.listAvailable();
    }

    @PostMapping("/{tableId}/release")
    public CafeTable release(@PathVariable Long tableId) {
        return tableService.releaseTable(tableId);
    }
}
