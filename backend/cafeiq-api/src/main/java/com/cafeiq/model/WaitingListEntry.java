package com.cafeiq.model;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "waiting_list")
public class WaitingListEntry {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "guest_name", nullable = false, length = 120)
    private String guestName;

    @Column(name = "phone_number", nullable = false, length = 30)
    private String phoneNumber;

    @Column(name = "party_size", nullable = false)
    private int partySize;

    @Column(nullable = false, length = 20)
    private String status = "WAITING";

    @Column(name = "created_at", nullable = false)
    private Instant createdAt = Instant.now();

    public WaitingListEntry() {}

    public Long getId() { return id; }
    public String getGuestName() { return guestName; }
    public void setGuestName(String guestName) { this.guestName = guestName; }
    public String getPhoneNumber() { return phoneNumber; }
    public void setPhoneNumber(String phoneNumber) { this.phoneNumber = phoneNumber; }
    public int getPartySize() { return partySize; }
    public void setPartySize(int partySize) { this.partySize = partySize; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public Instant getCreatedAt() { return createdAt; }
}
