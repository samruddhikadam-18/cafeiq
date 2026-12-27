package com.cafeiq.model;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "agent_action_logs")
public class AgentActionLog {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "agent_name", nullable = false, length = 60)
    private String agentName;

    @Column(name = "tool_name", nullable = false, length = 80)
    private String toolName;

    @Column(name = "visit_id")
    private Long visitId;

    @Column(name = "arguments_json", length = 2000)
    private String argumentsJson;

    @Column(name = "result_status", nullable = false, length = 20)
    private String resultStatus;

    @Column(name = "result_summary", length = 2000)
    private String resultSummary;

    @Column(name = "latency_ms", nullable = false)
    private long latencyMs = 0;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt = Instant.now();

    public AgentActionLog() {}

    public Long getId() { return id; }
    public String getAgentName() { return agentName; }
    public void setAgentName(String agentName) { this.agentName = agentName; }
    public String getToolName() { return toolName; }
    public void setToolName(String toolName) { this.toolName = toolName; }
    public Long getVisitId() { return visitId; }
    public void setVisitId(Long visitId) { this.visitId = visitId; }
    public String getArgumentsJson() { return argumentsJson; }
    public void setArgumentsJson(String argumentsJson) { this.argumentsJson = argumentsJson; }
    public String getResultStatus() { return resultStatus; }
    public void setResultStatus(String resultStatus) { this.resultStatus = resultStatus; }
    public String getResultSummary() { return resultSummary; }
    public void setResultSummary(String resultSummary) { this.resultSummary = resultSummary; }
    public long getLatencyMs() { return latencyMs; }
    public void setLatencyMs(long latencyMs) { this.latencyMs = latencyMs; }
    public Instant getCreatedAt() { return createdAt; }
}
