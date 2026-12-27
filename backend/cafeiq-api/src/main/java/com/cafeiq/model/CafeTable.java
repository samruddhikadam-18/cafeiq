package com.cafeiq.model;

import jakarta.persistence.*;

@Entity
@Table(name = "cafe_tables")
public class CafeTable {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "table_code", nullable = false, unique = true, length = 20)
    private String tableCode;

    @Column(nullable = false)
    private int capacity;

    @Column(nullable = false, length = 40)
    private String zone;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private TableStatus status = TableStatus.AVAILABLE;

    @Version
    private Long version = 0L;

    public CafeTable() {}

    public CafeTable(String tableCode, int capacity, String zone) {
        this.tableCode = tableCode;
        this.capacity = capacity;
        this.zone = zone;
    }

    public Long getId() { return id; }
    public String getTableCode() { return tableCode; }
    public void setTableCode(String tableCode) { this.tableCode = tableCode; }
    public int getCapacity() { return capacity; }
    public void setCapacity(int capacity) { this.capacity = capacity; }
    public String getZone() { return zone; }
    public void setZone(String zone) { this.zone = zone; }
    public TableStatus getStatus() { return status; }
    public void setStatus(TableStatus status) { this.status = status; }
    public Long getVersion() { return version; }
}
