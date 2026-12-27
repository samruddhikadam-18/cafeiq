package com.cafeiq.controller;

import com.cafeiq.model.AgentActionLog;
import com.cafeiq.repository.AgentActionLogRepository;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/agent-logs")
public class AgentLogController {
    private final AgentActionLogRepository logRepo;

    public AgentLogController(AgentActionLogRepository logRepo) {
        this.logRepo = logRepo;
    }

    @GetMapping
    public List<AgentActionLog> list() {
        return logRepo.findTop100ByOrderByCreatedAtDesc();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public AgentActionLog record(@RequestBody AgentActionLog entry) {
        return logRepo.save(entry);
    }
}
