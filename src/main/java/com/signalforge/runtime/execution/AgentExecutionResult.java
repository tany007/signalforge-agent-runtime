package com.signalforge.runtime.execution;

import java.util.UUID;

public record AgentExecutionResult(
        UUID missionId,
        String agentType,
        UUID executionId,
        ExecutionStatus status,
        String output,
        String sources) {

    public static AgentExecutionResult completed(AgentExecutionRequest request, String output, String sources) {
        return new AgentExecutionResult(
                request.missionId(), request.agentType(), request.executionId(),
                ExecutionStatus.COMPLETED, output, sources);
    }
}
