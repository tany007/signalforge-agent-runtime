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
        String error) {
}
