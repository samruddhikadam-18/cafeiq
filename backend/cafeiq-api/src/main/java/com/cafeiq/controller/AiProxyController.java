package com.cafeiq.controller;

import com.cafeiq.model.AgentActionLog;
import com.cafeiq.repository.AgentActionLogRepository;
import com.cafeiq.service.AnalyticsService;
import com.cafeiq.service.KitchenService;
import com.cafeiq.service.MenuService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.client.RestClient;

import java.math.BigDecimal;
import java.util.*;

@RestController
@RequestMapping("/api/ai")
public class AiProxyController {
    private final RestClient restClient;
    private final MenuService menuService;
    private final AnalyticsService analyticsService;
    private final KitchenService kitchenService;
    private final AgentActionLogRepository logRepo;

    public AiProxyController(
            @Value("${cafeiq.ai.service-url:http://localhost:8000}") String aiServiceUrl,
            MenuService menuService,
            AnalyticsService analyticsService,
            KitchenService kitchenService,
            AgentActionLogRepository logRepo) {
        this.restClient = RestClient.builder().baseUrl(aiServiceUrl).build();
        this.menuService = menuService;
        this.analyticsService = analyticsService;
        this.kitchenService = kitchenService;
        this.logRepo = logRepo;
    }

    @SuppressWarnings("unchecked")
    @PostMapping("/chat")
    public Map<String, Object> chat(@RequestBody Map<String, Object> body, jakarta.servlet.http.HttpServletRequest req) {
        long start = System.currentTimeMillis();
        // Enforce server-derived role; never trust client-supplied OWNER spoofing
        String verifiedRole = req.getAttribute("staffRole") != null
                ? String.valueOf(req.getAttribute("staffRole"))
                : "CUSTOMER";
        Map<String, Object> sanitized = new HashMap<>(body);
        sanitized.put("role", verifiedRole);
        try {
            Map<String, Object> response = restClient.post()
                    .uri("/ai/chat")
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(sanitized)
                    .retrieve()
                    .body(Map.class);
            if (response != null) return response;
        } catch (Exception ignored) {
            // Graceful deterministic fallback when Python AI service is offline
        }
        return deterministicFallback(sanitized, System.currentTimeMillis() - start);
    }

    @SuppressWarnings("unchecked")
    @PostMapping("/recommend")
    public Map<String, Object> recommend(@RequestBody Map<String, Object> body) {
        try {
            Map<String, Object> response = restClient.post()
                    .uri("/ai/recommend")
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(body)
                    .retrieve()
                    .body(Map.class);
            if (response != null) return response;
        } catch (Exception ignored) {
        }
        return deterministicRecommend(body);
    }

    private Map<String, Object> deterministicFallback(Map<String, Object> body, long elapsed) {
        String message = String.valueOf(body.getOrDefault("message", "")).toLowerCase();
        String role = String.valueOf(body.getOrDefault("role", "CUSTOMER")).toUpperCase();
        Long visitId = body.get("visitId") instanceof Number n ? n.longValue() : null;

        String agent = "CafeOrchestratorAgent";
        String reply;
        List<Map<String, Object>> suggestedItems = List.of();
        List<String> toolCalls = new ArrayList<>();

        if ("OWNER".equals(role) || message.contains("sold") || message.contains("revenue")
                || message.contains("analytics") || message.contains("popular") || message.contains("low stock")) {
            if (!"OWNER".equals(role)) {
                return Map.of(
                        "agent", "CafeOrchestratorAgent",
                        "mode", "builtin-fallback",
                        "message", "Authorization denied: Business analytics tools are restricted to the Owner role.",
                        "toolCalls", List.of(),
                        "items", List.of()
                );
            }
            agent = "AnalyticsAgent";
            toolCalls.add("analytics.get_daily_sales");
            Map<String, Object> summary = analyticsService.getSummary();
            reply = "Today's Revenue: ₹" + summary.get("totalRevenue")
                    + " | Gross Orders: ₹" + summary.get("grossOrderValue")
                    + " across " + summary.get("totalOrders") + " orders. "
                    + "Average Rating: " + summary.get("averageRating") + "/5. "
                    + "Active Visits: " + summary.get("activeVisits") + ".";
        } else if (message.contains("delay") || message.contains("status") || message.contains("where is my order") || message.contains("kitchen")) {
            agent = "OperationsAgent";
            toolCalls.add("kitchen.get_queue");
            int queueSize = kitchenService.getActiveQueue().size();
            reply = "I checked the kitchen queue. There are currently " + queueSize
                    + " active tickets in preparation. Estimated prep time is ~10–14 minutes. Would you like me to notify a waiter for priority assistance?";
        } else {
            agent = "RecommendationAgent";
            toolCalls.add("menu.search_items");
            Map<String, Object> rec = deterministicRecommend(body);
            suggestedItems = (List<Map<String, Object>>) rec.get("items");
            reply = String.valueOf(rec.get("message"));
        }

        AgentActionLog logEntry = new AgentActionLog();
        logEntry.setAgentName(agent);
        logEntry.setToolName(String.join(",", toolCalls));
        logEntry.setVisitId(visitId);
        logEntry.setArgumentsJson("{\"message\":\"" + message.replace("\"", "'") + "\"}");
        logEntry.setResultStatus("SUCCESS");
        logEntry.setResultSummary("Fallback mode: " + reply.substring(0, Math.min(reply.length(), 180)));
        logEntry.setLatencyMs(elapsed);
        logRepo.save(logEntry);

        return Map.of(
                "agent", agent,
                "mode", "builtin-fallback",
                "message", reply,
                "toolCalls", toolCalls,
                "items", suggestedItems
        );
    }

    private Map<String, Object> deterministicRecommend(Map<String, Object> body) {
        String message = String.valueOf(body.getOrDefault("message", "")).toLowerCase();
        BigDecimal budget = new BigDecimal("500");
        if (body.get("budget") != null) {
            try { budget = new BigDecimal(String.valueOf(body.get("budget"))); } catch (Exception ignored) {}
        } else {
            var matcher = java.util.regex.Pattern.compile("(\\d{2,4})").matcher(message);
            if (matcher.find()) {
                budget = new BigDecimal(matcher.group(1));
            }
        }
        boolean spicy = message.contains("spicy") || Boolean.TRUE.equals(body.get("spicy"));
        boolean surprise = message.contains("surprise") || Boolean.TRUE.equals(body.get("surprise"));

        List<Map<String, Object>> available = menuService.listMenuWithAvailability(false).stream()
                .filter(m -> Boolean.TRUE.equals(m.get("available")))
                .toList();

        List<Map<String, Object>> picked = new ArrayList<>();
        BigDecimal total = BigDecimal.ZERO;
        List<Map<String, Object>> candidates = new ArrayList<>(available);
        if (surprise) {
            Collections.shuffle(candidates);
        } else if (spicy) {
            candidates.sort((a, b) -> Integer.compare(
                    ((Number) b.getOrDefault("spicyLevel", 0)).intValue(),
                    ((Number) a.getOrDefault("spicyLevel", 0)).intValue()));
        }

        for (Map<String, Object> item : candidates) {
            BigDecimal price = new BigDecimal(String.valueOf(item.get("price")));
            if (total.add(price).compareTo(budget) <= 0 && picked.size() < 3) {
                picked.add(item);
                total = total.add(price);
            }
        }
        String names = picked.stream().map(m -> String.valueOf(m.get("name"))).reduce((a, b) -> a + " + " + b).orElse("no items within budget");
        String msg = picked.isEmpty()
                ? "I couldn't find available items within ₹" + budget + ". Try increasing your budget slightly."
                : "Here's a curated combo within ₹" + budget + ": " + names + " (Total: ₹" + total + "). Tap below to add to your cart!";
        return Map.of("agent", "RecommendationAgent", "budget", budget, "total", total, "items", picked, "message", msg);
    }
}
