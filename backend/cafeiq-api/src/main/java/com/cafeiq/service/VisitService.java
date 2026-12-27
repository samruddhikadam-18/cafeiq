package com.cafeiq.service;

import com.cafeiq.model.*;
import com.cafeiq.repository.CafeTableRepository;
import com.cafeiq.repository.QrTokenRepository;
import com.cafeiq.repository.VisitRepository;
import com.cafeiq.repository.WaitingListRepository;
import com.cafeiq.security.GuestSessionStore;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.Instant;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.*;

@Service
public class VisitService {
    private final VisitRepository visitRepo;
    private final CafeTableRepository tableRepo;
    private final QrTokenRepository qrTokenRepo;
    private final WaitingListRepository waitingListRepo;
    private final GuestSessionStore guestSessionStore;
    private final EventService eventService;
    private final long qrExpirationMinutes;
    private final SecureRandom random = new SecureRandom();

    public VisitService(
            VisitRepository visitRepo,
            CafeTableRepository tableRepo,
            QrTokenRepository qrTokenRepo,
            WaitingListRepository waitingListRepo,
            GuestSessionStore guestSessionStore,
            EventService eventService,
            @Value("${cafeiq.qr.expiration-minutes:15}") long qrExpirationMinutes) {
        this.visitRepo = visitRepo;
        this.tableRepo = tableRepo;
        this.qrTokenRepo = qrTokenRepo;
        this.waitingListRepo = waitingListRepo;
        this.guestSessionStore = guestSessionStore;
        this.eventService = eventService;
        this.qrExpirationMinutes = qrExpirationMinutes;
    }

    public List<Visit> listAll() {
        return visitRepo.findAllByOrderByCheckedInAtDesc();
    }

    public List<Visit> listActive() {
        return visitRepo.findByStatusNotOrderByCheckedInAtDesc(VisitStatus.CLOSED);
    }

    public Visit getById(Long visitId) {
        return visitRepo.findById(visitId)
                .orElseThrow(() -> new NoSuchElementException("Visit not found: " + visitId));
    }

    public Visit getByCode(String visitCode) {
        return visitRepo.findByVisitCode(visitCode)
                .orElseThrow(() -> new NoSuchElementException("Visit not found: " + visitCode));
    }

    @Transactional
    public Map<String, Object> checkIn(String guestName, String phoneNumber, int partySize,
                                       JourneyType journeyType, Long tableId, String notes) {
        Visit visit = new Visit();
        visit.setVisitCode(generateVisitCode());
        visit.setGuestName(guestName.trim());
        visit.setPhoneNumber(phoneNumber.trim());
        visit.setPartySize(Math.max(1, partySize));
        visit.setJourneyType(journeyType != null ? journeyType : JourneyType.SELF_SERVICE);
        visit.setStatus(VisitStatus.CHECKED_IN);
        visit.setNotes(notes);
        Visit saved = visitRepo.save(visit);

        eventService.recordEvent("VisitCreated", "Visit", String.valueOf(saved.getId()),
                Map.of(
                        "visitId", saved.getId(),
                        "visitCode", saved.getVisitCode(),
                        "guestName", saved.getGuestName(),
                        "journeyType", saved.getJourneyType().name()
                ));

        if (tableId != null) {
            saved = assignTable(saved.getId(), tableId);
        }

        QrToken qrToken = null;
        if (saved.getJourneyType() == JourneyType.SELF_SERVICE) {
            qrToken = generateQrToken(saved.getId());
        }

        Map<String, Object> resp = new LinkedHashMap<>();
        resp.put("visit", saved);
        if (qrToken != null) {
            resp.put("qrToken", Map.of(
                    "token", qrToken.getToken(),
                    "expiresAt", qrToken.getExpiresAt().toString(),
                    "redeemUrl", "/customer?qr=" + qrToken.getToken()
            ));
        }
        return resp;
    }

    @Transactional
    public QrToken generateQrToken(Long visitId) {
        Visit visit = getById(visitId);
        if (visit.getStatus() == VisitStatus.CLOSED) {
            throw new IllegalStateException("Cannot generate QR token for a closed visit.");
        }
        byte[] bytes = new byte[18];
        random.nextBytes(bytes);
        String tokenStr = "QR-" + Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        QrToken qr = new QrToken();
        qr.setToken(tokenStr);
        qr.setVisit(visit);
        qr.setExpiresAt(Instant.now().plusSeconds(qrExpirationMinutes * 60));
        return qrTokenRepo.save(qr);
    }

    @Transactional
    public Map<String, Object> redeemQrToken(String tokenStr) {
        QrToken qr = qrTokenRepo.findByToken(tokenStr)
                .orElseThrow(() -> new IllegalArgumentException("Invalid QR token."));
        if (qr.isRedeemed()) {
            throw new IllegalStateException("QR token has already been redeemed.");
        }
        if (Instant.now().isAfter(qr.getExpiresAt())) {
            throw new IllegalStateException("QR token has expired.");
        }
        Visit visit = qr.getVisit();
        if (visit.getStatus() == VisitStatus.CLOSED) {
            throw new IllegalStateException("Visit is already closed.");
        }
        qr.setRedeemed(true);
        qr.setRedeemedAt(Instant.now());
        qrTokenRepo.save(qr);

        GuestSessionStore.GuestSession session = guestSessionStore.createSession(
                visit.getId(), visit.getVisitCode(), visit.getGuestName(), 6 * 3600);

        return Map.of(
                "sessionToken", session.sessionId(),
                "visit", visit,
                "expiresAt", Instant.ofEpochSecond(session.expiresAtEpochSec()).toString()
        );
    }

    @Transactional
    public Visit assignTable(Long visitId, Long tableId) {
        Visit visit = getById(visitId);
        if (visit.getStatus() == VisitStatus.CLOSED) {
            throw new IllegalStateException("Cannot assign a table to a closed visit.");
        }
        CafeTable target = tableRepo.findById(tableId)
                .orElseThrow(() -> new NoSuchElementException("Table not found: " + tableId));

        if (visit.getTable() != null && visit.getTable().getId().equals(target.getId())) {
            return visit;
        }
        if (target.getStatus() != TableStatus.AVAILABLE) {
            throw new IllegalStateException("Table " + target.getTableCode() + " is not available (status: " + target.getStatus() + ").");
        }

        if (visit.getTable() != null) {
            CafeTable previous = visit.getTable();
            previous.setStatus(TableStatus.CLEANING);
            tableRepo.save(previous);
        }

        target.setStatus(TableStatus.OCCUPIED);
        tableRepo.save(target);

        visit.setTable(target);
        if (visit.getStatus() == VisitStatus.CHECKED_IN) {
            visit.setStatus(VisitStatus.SEATED);
        }
        Visit saved = visitRepo.save(visit);

        eventService.recordEvent("TableAssigned", "Visit", String.valueOf(saved.getId()),
                Map.of(
                        "visitId", saved.getId(),
                        "visitCode", saved.getVisitCode(),
                        "tableId", target.getId(),
                        "tableCode", target.getTableCode()
                ));
        return saved;
    }

    public List<WaitingListEntry> getWaitingList() {
        return waitingListRepo.findByStatusOrderByCreatedAtAsc("WAITING");
    }

    @Transactional
    public WaitingListEntry addToWaitingList(String guestName, String phoneNumber, int partySize) {
        WaitingListEntry entry = new WaitingListEntry();
        entry.setGuestName(guestName.trim());
        entry.setPhoneNumber(phoneNumber.trim());
        entry.setPartySize(Math.max(1, partySize));
        entry.setStatus("WAITING");
        return waitingListRepo.save(entry);
    }

    @Transactional
    public WaitingListEntry seatWaitingEntry(Long entryId) {
        WaitingListEntry entry = waitingListRepo.findById(entryId)
                .orElseThrow(() -> new NoSuchElementException("Waiting list entry not found: " + entryId));
        entry.setStatus("SEATED");
        return waitingListRepo.save(entry);
    }

    private String generateVisitCode() {
        String date = LocalDate.now().format(DateTimeFormatter.ofPattern("yyyyMMdd"));
        int suffix = 1000 + random.nextInt(9000);
        return "VIS-" + date + "-" + suffix;
    }
}
