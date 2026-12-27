package com.cafeiq.security;

import java.util.Optional;

public interface GuestSessionStore {
    record GuestSession(String sessionId, Long visitId, String visitCode, String guestName, long expiresAtEpochSec) {}

    GuestSession createSession(Long visitId, String visitCode, String guestName, long ttlSeconds);
    Optional<GuestSession> getSession(String sessionId);
    void invalidateByVisitId(Long visitId);
    void invalidateSession(String sessionId);
}
