package com.signalforge.runtime.execution;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.util.Map;
import java.util.UUID;

public record AgentExecutionRequest(
        @NotNull UUID missionId,
        @NotBlank String agentType,
        @NotNull UUID executionId,
        @NotNull String input,
        @NotNull Map<String, Object> variables
       ) {
}
