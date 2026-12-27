package com.cafeiq.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.context.annotation.Profile;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.Optional;
import java.util.Set;

@Component
@Profile("prod")
public class RedisGuestSessionStore implements GuestSessionStore {
    private static final String PREFIX = "cafeiq:guest_session:";
    private static final String VISIT_PREFIX = "cafeiq:visit_sessions:";

    private final StringRedisTemplate redis;
    private final ObjectMapper objectMapper = new ObjectMapper();
    private final SecureRandom random = new SecureRandom();

    public RedisGuestSessionStore(StringRedisTemplate redis) {
        this.redis = redis;
    }

    @Override
    public GuestSession createSession(Long visitId, String visitCode, String guestName, long ttlSeconds) {
        try {
            byte[] bytes = new byte[24];
            random.nextBytes(bytes);
            String sid = "gs_" + Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
            long exp = Instant.now().plusSeconds(ttlSeconds).getEpochSecond();
            GuestSession session = new GuestSession(sid, visitId, visitCode, guestName, exp);
            redis.opsForValue().set(PREFIX + sid, objectMapper.writeValueAsString(session), Duration.ofSeconds(ttlSeconds));
            redis.opsForSet().add(VISIT_PREFIX + visitId, sid);
            redis.expire(VISIT_PREFIX + visitId, Duration.ofSeconds(ttlSeconds));
            return session;
        } catch (Exception e) {
            throw new RuntimeException("Failed to create Redis guest session", e);
        }
    }

    @Override
    public Optional<GuestSession> getSession(String sessionId) {
        if (sessionId == null || sessionId.isBlank()) return Optional.empty();
        try {
            String raw = redis.opsForValue().get(PREFIX + sessionId);
            if (raw == null) return Optional.empty();
            return Optional.of(objectMapper.readValue(raw, GuestSession.class));
        } catch (Exception e) {
            return Optional.empty();
        }
    }

    @Override
    public void invalidateByVisitId(Long visitId) {
        Set<String> sids = redis.opsForSet().members(VISIT_PREFIX + visitId);
        if (sids != null) {
            for (String sid : sids) {
                redis.delete(PREFIX + sid);
            }
        }
        redis.delete(VISIT_PREFIX + visitId);
    }

    @Override
    public void invalidateSession(String sessionId) {
        redis.delete(PREFIX + sessionId);
    }
}
