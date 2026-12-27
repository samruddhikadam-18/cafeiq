package com.cafeiq.security;

import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

@Component
@Profile("!prod")
public class InMemoryGuestSessionStore implements GuestSessionStore {
    private final Map<String, GuestSession> sessions = new ConcurrentHashMap<>();
    private final SecureRandom random = new SecureRandom();

    @Override
    public GuestSession createSession(Long visitId, String visitCode, String guestName, long ttlSeconds) {
        byte[] bytes = new byte[24];
        random.nextBytes(bytes);
        String sid = "gs_" + Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        long exp = Instant.now().plusSeconds(ttlSeconds).getEpochSecond();
        GuestSession session = new GuestSession(sid, visitId, visitCode, guestName, exp);
        sessions.put(sid, session);
        return session;
    }

    @Override
    public Optional<GuestSession> getSession(String sessionId) {
        if (sessionId == null || sessionId.isBlank()) return Optional.empty();
        GuestSession s = sessions.get(sessionId);
        if (s == null) return Optional.empty();
        if (Instant.now().getEpochSecond() > s.expiresAtEpochSec()) {
            sessions.remove(sessionId);
            return Optional.empty();
        }
        return Optional.of(s);
    }

    @Override
    public void invalidateByVisitId(Long visitId) {
        sessions.entrySet().removeIf(e -> e.getValue().visitId().equals(visitId));
    }

    @Override
    public void invalidateSession(String sessionId) {
        sessions.remove(sessionId);
    }
}
