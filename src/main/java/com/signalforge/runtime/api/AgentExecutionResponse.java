package com.signalforge.runtime.api;

import com.signalforge.runtime.execution.AgentExecutionResult;

import java.util.UUID;

public record AgentExecutionResponse(
        UUID missionId,
        String agentType,
        UUID executionId,
        String status,
        String output,
        String sources) {

    public static AgentExecutionResponse from(AgentExecutionResult result) {
        return new AgentExecutionResponse(
                result.missionId(),
                result.agentType(),
                result.executionId(),
                result.status().name(),
                result.output(),
                result.sources());
    }
}
