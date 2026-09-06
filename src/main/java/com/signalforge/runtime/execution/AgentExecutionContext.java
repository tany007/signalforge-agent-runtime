package com.signalforge.runtime.execution;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public record AgentExecutionContext(
        UUID missionId,
        UUID executionId,
        String agentType,
        Object mission,
        Object workflowExecution,
        Object memory,
        List<Object> documents,
        Map<String, Object> variables) {

    public AgentExecutionContext {
        documents = documents == null ? List.of() : List.copyOf(documents);
        variables = variables == null ? Map.of() : Collections.unmodifiableMap(variables);
    }

    public static AgentExecutionContext from(AgentExecutionRequest request) {
        return new AgentExecutionContext(
                request.missionId(), request.executionId(), request.agentType(),
                null, null, null, List.of(), Map.of());
    }
}
