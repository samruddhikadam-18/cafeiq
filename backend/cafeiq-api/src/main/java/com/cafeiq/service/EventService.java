package com.cafeiq.service;

import com.cafeiq.model.OutboxEvent;
import com.cafeiq.repository.OutboxEventRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;

@Service
public class EventService {
    private static final Logger log = LoggerFactory.getLogger(EventService.class);

    private final OutboxEventRepository outboxRepo;
    private final ObjectMapper objectMapper;
    private final CopyOnWriteArrayList<SseEmitter> emitters = new CopyOnWriteArrayList<>();

    public EventService(OutboxEventRepository outboxRepo, ObjectMapper objectMapper) {
        this.outboxRepo = outboxRepo;
        this.objectMapper = objectMapper;
    }

    @Transactional
    public OutboxEvent recordEvent(String eventType, String aggregateType, String aggregateId, Map<String, Object> data) {
        try {
            String json = objectMapper.writeValueAsString(data);
            OutboxEvent event = new OutboxEvent(eventType, aggregateType, aggregateId, json);
            return outboxRepo.save(event);
        } catch (Exception e) {
            throw new RuntimeException("Failed to serialize outbox event: " + eventType, e);
        }
    }

    public SseEmitter subscribe() {
        SseEmitter emitter = new SseEmitter(0L);
        emitters.add(emitter);
        emitter.onCompletion(() -> emitters.remove(emitter));
        emitter.onTimeout(() -> emitters.remove(emitter));
        emitter.onError(e -> emitters.remove(emitter));
        try {
            emitter.send(SseEmitter.event().name("connected").data("{\"status\":\"connected\"}"));
        } catch (IOException e) {
            emitters.remove(emitter);
        }
        return emitter;
    }

    @Scheduled(fixedDelay = 750)
    @Transactional
    public void publishPendingEvents() {
        List<OutboxEvent> pending = outboxRepo.findByStatusOrderByIdAsc("PENDING");
        for (OutboxEvent event : pending) {
            try {
                broadcast(event);
                event.setStatus("PUBLISHED");
                event.setPublishedAt(Instant.now());
                outboxRepo.save(event);
            } catch (Exception e) {
                event.setRetryCount(event.getRetryCount() + 1);
                if (event.getRetryCount() >= 5) {
                    event.setStatus("FAILED");
                }
                outboxRepo.save(event);
                log.warn("Failed publishing outbox event {}: {}", event.getId(), e.getMessage());
            }
        }
    }

    private void broadcast(OutboxEvent event) throws Exception {
        String envelope = objectMapper.writeValueAsString(Map.of(
                "id", event.getId(),
                "eventType", event.getEventType(),
                "aggregateType", event.getAggregateType(),
                "aggregateId", event.getAggregateId(),
                "payload", event.getPayload(),
                "createdAt", event.getCreatedAt().toString()
        ));
        for (SseEmitter emitter : emitters) {
            try {
                emitter.send(SseEmitter.event()
                        .id(String.valueOf(event.getId()))
                        .name(event.getEventType())
                        .data(envelope));
            } catch (Exception ex) {
                emitters.remove(emitter);
            }
        }
    }

    public List<OutboxEvent> recentEvents() {
        return outboxRepo.findTop50ByOrderByIdDesc();
    }

    public List<OutboxEvent> eventsSince(Long sinceId) {
        return outboxRepo.findByIdGreaterThanOrderByIdAsc(sinceId);
    }
}
