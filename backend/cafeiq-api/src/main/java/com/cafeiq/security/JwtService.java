package com.cafeiq.security;

import com.cafeiq.model.Role;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Base64;
import java.util.Map;
import java.util.Optional;

@Service
public class JwtService {
    private final byte[] secret;
    private final long expirationHours;
    private final ObjectMapper objectMapper = new ObjectMapper();

    public JwtService(
            @Value("${cafeiq.jwt.secret}") String secret,
            @Value("${cafeiq.jwt.expiration-hours:24}") long expirationHours) {
        this.secret = secret.getBytes(StandardCharsets.UTF_8);
        this.expirationHours = expirationHours;
    }

    public String generateToken(Long userId, String username, Role role, String fullName) {
        try {
            String header = b64(objectMapper.writeValueAsBytes(Map.of("alg", "HS256", "typ", "JWT")));
            long exp = Instant.now().plusSeconds(expirationHours * 3600).getEpochSecond();
            Map<String, Object> payloadMap = Map.of(
                    "sub", username,
                    "uid", userId,
                    "role", role.name(),
                    "name", fullName,
                    "exp", exp
            );
            String payload = b64(objectMapper.writeValueAsBytes(payloadMap));
            String signature = sign(header + "." + payload);
            return header + "." + payload + "." + signature;
        } catch (Exception e) {
            throw new RuntimeException("Failed to generate JWT", e);
        }
    }

    @SuppressWarnings("unchecked")
    public Optional<Map<String, Object>> validateAndParse(String token) {
        try {
            if (token == null || token.isBlank()) return Optional.empty();
            String[] parts = token.split("\\.");
            if (parts.length != 3) return Optional.empty();
            String expected = sign(parts[0] + "." + parts[1]);
            if (!constantTimeEquals(expected, parts[2])) return Optional.empty();
            byte[] json = Base64.getUrlDecoder().decode(parts[1]);
            Map<String, Object> claims = objectMapper.readValue(json, Map.class);
            Number exp = (Number) claims.get("exp");
            if (exp == null || Instant.now().getEpochSecond() > exp.longValue()) return Optional.empty();
            return Optional.of(claims);
        } catch (Exception e) {
            return Optional.empty();
        }
    }

    private String sign(String data) throws Exception {
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(secret, "HmacSHA256"));
        return b64(mac.doFinal(data.getBytes(StandardCharsets.UTF_8)));
    }

    private String b64(byte[] bytes) {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private boolean constantTimeEquals(String a, String b) {
        byte[] ab = a.getBytes(StandardCharsets.UTF_8);
        byte[] bb = b.getBytes(StandardCharsets.UTF_8);
        if (ab.length != bb.length) return false;
        int res = 0;
        for (int i = 0; i < ab.length; i++) res |= ab[i] ^ bb[i];
        return res == 0;
    }
}
