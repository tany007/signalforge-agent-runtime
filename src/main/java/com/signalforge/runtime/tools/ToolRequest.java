package com.signalforge.runtime.tools;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.util.Map;
import java.util.UUID;

public record ToolRequest(
        @NotNull UUID toolExecutionId,
        @NotNull UUID agentExecutionId,
        @NotNull UUID missionId,
        @NotBlank String toolName,
        Map<String, Object> arguments) {

    public ToolRequest {
        arguments = arguments == null ? Map.of() : Map.copyOf(arguments);
    }
}
