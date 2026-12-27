package com.cafeiq.controller;

import com.cafeiq.model.OutboxEvent;
import com.cafeiq.service.EventService;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.List;

@RestController
@RequestMapping("/api/events")
public class EventController {
    private final EventService eventService;

    public EventController(EventService eventService) {
        this.eventService = eventService;
    }

    @GetMapping(path = "/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter stream() {
        return eventService.subscribe();
    }

    @GetMapping
    public List<OutboxEvent> list(@RequestParam(required = false) Long sinceId) {
        return sinceId != null ? eventService.eventsSince(sinceId) : eventService.recentEvents();
    }
}
