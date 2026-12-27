package com.cafeiq.service;

import com.cafeiq.model.CafeTable;
import com.cafeiq.model.TableStatus;
import com.cafeiq.repository.CafeTableRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;

@Service
public class TableService {
    private final CafeTableRepository tableRepo;
    private final EventService eventService;

    public TableService(CafeTableRepository tableRepo, EventService eventService) {
        this.tableRepo = tableRepo;
        this.eventService = eventService;
    }

    public List<CafeTable> listAll() {
        return tableRepo.findAllByOrderByTableCodeAsc();
    }

    public List<CafeTable> listAvailable() {
        return tableRepo.findByStatusOrderByTableCodeAsc(TableStatus.AVAILABLE);
    }

    @Transactional
    public CafeTable releaseTable(Long tableId) {
        CafeTable table = tableRepo.findById(tableId)
                .orElseThrow(() -> new NoSuchElementException("Table not found: " + tableId));
        table.setStatus(TableStatus.AVAILABLE);
        CafeTable saved = tableRepo.save(table);
        eventService.recordEvent("TableReleased", "Table", String.valueOf(saved.getId()),
                Map.of("tableId", saved.getId(), "tableCode", saved.getTableCode(), "status", saved.getStatus().name()));
        return saved;
    }
}
