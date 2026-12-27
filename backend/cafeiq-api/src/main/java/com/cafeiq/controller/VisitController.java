package com.cafeiq.controller;

import com.cafeiq.model.JourneyType;
import com.cafeiq.model.QrToken;
import com.cafeiq.model.Visit;
import com.cafeiq.model.WaitingListEntry;
import com.cafeiq.service.VisitService;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/visits")
public class VisitController {
    private final VisitService visitService;

    public VisitController(VisitService visitService) {
        this.visitService = visitService;
    }

    public record CheckInRequest(String guestName, String phoneNumber, Integer partySize,
                                 JourneyType journeyType, Long tableId, String notes) {}
    public record AssignTableRequest(Long tableId) {}
    public record WaitlistRequest(String guestName, String phoneNumber, Integer partySize) {}

    @GetMapping
    public List<Visit> listVisits(@RequestParam(defaultValue = "false") boolean activeOnly) {
        return activeOnly ? visitService.listActive() : visitService.listAll();
    }

    @GetMapping("/{visitId}")
    public Visit getVisit(@PathVariable Long visitId) {
        return visitService.getById(visitId);
    }

    @GetMapping("/by-code/{visitCode}")
    public Visit getByCode(@PathVariable String visitCode) {
        return visitService.getByCode(visitCode);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Map<String, Object> checkIn(@RequestBody CheckInRequest req) {
        return visitService.checkIn(
                req.guestName() != null ? req.guestName() : "Guest",
                req.phoneNumber() != null ? req.phoneNumber() : "",
                req.partySize() != null ? req.partySize() : 2,
                req.journeyType(),
                req.tableId(),
                req.notes()
        );
    }

    @PostMapping("/{visitId}/qr-token")
    @ResponseStatus(HttpStatus.CREATED)
    public Map<String, Object> generateQr(@PathVariable Long visitId) {
        QrToken qr = visitService.generateQrToken(visitId);
        return Map.of(
                "token", qr.getToken(),
                "visitId", qr.getVisit().getId(),
                "visitCode", qr.getVisit().getVisitCode(),
                "expiresAt", qr.getExpiresAt().toString(),
                "redeemUrl", "/customer?qr=" + qr.getToken()
        );
    }

    @PostMapping("/{visitId}/table")
    public Visit assignTable(@PathVariable Long visitId, @RequestBody AssignTableRequest req) {
        return visitService.assignTable(visitId, req.tableId());
    }

    @GetMapping("/waiting-list")
    public List<WaitingListEntry> waitingList() {
        return visitService.getWaitingList();
    }

    @PostMapping("/waiting-list")
    @ResponseStatus(HttpStatus.CREATED)
    public WaitingListEntry addWaiting(@RequestBody WaitlistRequest req) {
        return visitService.addToWaitingList(req.guestName(), req.phoneNumber(),
                req.partySize() != null ? req.partySize() : 2);
    }

    @PostMapping("/waiting-list/{entryId}/seat")
    public WaitingListEntry seatWaiting(@PathVariable Long entryId) {
        return visitService.seatWaitingEntry(entryId);
    }
}
