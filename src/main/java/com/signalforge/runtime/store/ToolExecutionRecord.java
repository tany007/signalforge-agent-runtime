package com.signalforge.runtime.store;

import com.signalforge.runtime.execution.ExecutionStatus;

import java.time.Instant;
import java.util.UUID;

public record ToolExecutionRecord(
        UUID toolExecutionId,
        UUID agentExecutionId,
        UUID missionId,
        String toolName,
        Instant startTime,
        Instant endTime,
        ExecutionStatus status,
        String error) {
}