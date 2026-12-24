package com.signalforge.runtime.store;

import com.signalforge.runtime.execution.ExecutionStatus;

import java.time.Instant;
import java.util.UUID;

public record AgentExecutionRecord(
        UUID executionId,
        UUID missionId,
        String workflowId,
        String stage,
        String agentName,
        String model,
        Instant startTime,
        Instant endTime,
        long inputTokens,
        long outputTokens,
        ExecutionStatus status,
        String error,
        String provider,
        long modelCallDurationMs) {

    public AgentExecutionRecord(UUID executionId, UUID missionId, String workflowId, String stage,
            String agentName, String model, Instant startTime, Instant endTime, long inputTokens,
            long outputTokens, ExecutionStatus status, String error) {
        this(executionId, missionId, workflowId, stage, agentName, model, startTime, endTime,
                inputTokens, outputTokens, status, error, null, 0);
    }
}
