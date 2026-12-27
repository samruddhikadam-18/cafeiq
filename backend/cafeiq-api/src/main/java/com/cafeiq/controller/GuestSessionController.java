package com.cafeiq.controller;

import com.cafeiq.config.SecurityConfig;
import com.cafeiq.security.GuestSessionStore;
import com.cafeiq.service.VisitService;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/guest-sessions")
public class GuestSessionController {
    private final VisitService visitService;

    public GuestSessionController(VisitService visitService) {
        this.visitService = visitService;
    }

    public record RedeemRequest(String token) {}

    @PostMapping("/redeem")
    public Map<String, Object> redeem(@RequestBody RedeemRequest req, jakarta.servlet.http.HttpServletRequest request, HttpServletResponse response) {
        Map<String, Object> result = visitService.redeemQrToken(req.token());
        String sid = (String) result.get("sessionToken");
        boolean isHttps = request.isSecure() || "https".equalsIgnoreCase(request.getHeader("X-Forwarded-Proto"));
        String sameSite = isHttps ? "None; Secure" : "Lax";
        response.addHeader("Set-Cookie",
                SecurityConfig.GUEST_SESSION_COOKIE + "=" + sid + "; Path=/; Max-Age=" + (6 * 3600) + "; HttpOnly; SameSite=" + sameSite);
        return result;
    }

    @GetMapping("/me")
    public Map<String, Object> currentSession(HttpServletRequest request) {
        GuestSessionStore.GuestSession gs = (GuestSessionStore.GuestSession) request.getAttribute("guestSession");
        if (gs == null) {
            throw new IllegalArgumentException("No active guest session.");
        }
        return Map.of(
                "sessionToken", gs.sessionId(),
                "visit", visitService.getById(gs.visitId())
        );
    }
}
